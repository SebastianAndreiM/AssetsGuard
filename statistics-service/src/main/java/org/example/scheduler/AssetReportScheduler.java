package org.example.scheduler;

import org.example.domain.AssetReport;
import org.example.metrics.CryptoGuardMetrics;
import org.example.repository.AssetReportRepository;
import org.example.service.AssetReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Component
public class AssetReportScheduler {

    private static final Logger log = LoggerFactory.getLogger(AssetReportScheduler.class);
    private static final Duration EXPIRATION_THRESHOLD = Duration.ofHours(24);
    
    private final AssetReportRepository repository;
    private final AssetReportService assetReportService;
    private final CryptoGuardMetrics metrics;

    public AssetReportScheduler(
            AssetReportRepository repository, 
            AssetReportService assetReportService,
            CryptoGuardMetrics metrics) {
        this.repository = repository;
        this.assetReportService = assetReportService;
        this.metrics = metrics;
    }

    /**
     * Hourly refresh job.
     * Refreshes all asset reports that are not currently processing.
     * 
     * Cron: Every hour at minute 0 (0 0 * * * ?)
     */
    @Scheduled(cron = "0 0 * * * ?")
    @Transactional
    public void hourlyRefresh() {
        log.info("Scheduler: Starting hourly refresh job");
        metrics.recordSchedulerRun("refresh");
        Instant startTime = Instant.now();
        
        // Auto-disable if no assets exist (cost control)
        long totalAssets = repository.count();
        if (totalAssets == 0) {
            log.info("Scheduler: No assets to refresh, skipping hourly refresh job");
            return;
        }
        
        List<AssetReport> allReports = repository.findAll();
        int processed = 0;
        int skipped = 0;
        int failed = 0;
        
        for (AssetReport report : allReports) {
            try {
                boolean refreshed = assetReportService.refreshReport(report);
                if (refreshed) {
                    processed++;
                } else {
                    skipped++;
                }
            } catch (Exception e) {
                log.error("Scheduler: Failed to refresh asset '{}'", report.getNormalizedKey(), e);
                failed++;
            }
        }
        
        Duration duration = Duration.between(startTime, Instant.now());
        log.info("Scheduler: Hourly refresh job completed - processed: {}, skipped: {}, failed: {}, duration: {} ms",
                processed, skipped, failed, duration.toMillis());
    }

    /**
     * Expired asset cleanup job.
     * Deletes assets that have not been accessed in the last 24 hours.
     * 
     * Cron: Every 30 minutes (0 *&#47;30 * * * ?)
     */
    @Scheduled(cron = "0 */30 * * * ?")
    @Transactional
    public void expiredAssetCleanup() {
        log.info("Scheduler: Starting expired asset cleanup job");
        metrics.recordSchedulerRun("cleanup");
        Instant startTime = Instant.now();
        
        Instant expirationThreshold = Instant.now().minus(EXPIRATION_THRESHOLD);
        
        // Count before deletion for logging
        List<AssetReport> allReports = repository.findAll();
        long expiredCount = allReports.stream()
                .filter(report -> report.getLastAccessedAt().isBefore(expirationThreshold))
                .count();
        
        if (expiredCount == 0) {
            log.info("Scheduler: No expired assets to clean up");
            return;
        }
        
        int deleted = repository.deleteExpiredAssets(expirationThreshold);
        
        Duration duration = Duration.between(startTime, Instant.now());
        log.info("Scheduler: Expired asset cleanup job completed - deleted: {} asset(s), duration: {} ms",
                deleted, duration.toMillis());
        
        // Log each deleted asset (if we can still access them before deletion)
        if (deleted > 0 && deleted <= 100) { // Only log if reasonable number
            allReports.stream()
                    .filter(report -> report.getLastAccessedAt().isBefore(expirationThreshold))
                    .forEach(report -> log.info("Scheduler: Deleted expired asset: '{}' (last accessed: {})",
                            report.getNormalizedKey(), report.getLastAccessedAt()));
        }
    }
}
