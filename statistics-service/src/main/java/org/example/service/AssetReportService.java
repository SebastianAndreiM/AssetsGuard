package org.example.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.ai.AiAnalysisProvider;
import org.example.ai.AiAnalysisResult;
import org.example.ai.AssetFacts;
import org.example.domain.AssetReport;
import org.example.domain.ReportFreshness;
import org.example.repository.AssetReportRepository;
import org.example.util.AssetKeyNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
public class AssetReportService {

    private static final Logger log = LoggerFactory.getLogger(AssetReportService.class);
    private static final Duration STALE_LOCK_THRESHOLD = Duration.ofMinutes(10);
    
    private final AssetReportRepository repository;
    private final AssetKeyNormalizer normalizer;
    private final FreshnessEvaluator freshnessEvaluator;
    private final AiAnalysisProvider aiProvider;
    private final ObjectMapper objectMapper;

    public AssetReportService(
            AssetReportRepository repository, 
            AssetKeyNormalizer normalizer,
            FreshnessEvaluator freshnessEvaluator,
            AiAnalysisProvider aiProvider) {
        this.repository = repository;
        this.normalizer = normalizer;
        this.freshnessEvaluator = freshnessEvaluator;
        this.aiProvider = aiProvider;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Gets or creates an asset report with freshness evaluation and concurrency control.
     * 
     * Behavior:
     * - FRESH: No lock needed, return report, update lastAccessedAt
     * - STALE/EXPIRED: Try to acquire lock, process if acquired, return "processing" if not
     * - Non-existent: Create new report with FRESH status
     */
    @Transactional
    public Optional<ProcessingResult> getOrCreateReport(String assetKey) {
        String normalized = normalizer.normalize(assetKey);
        log.info("Normalized asset key: '{}' -> '{}'", assetKey, normalized);
        
        // Release stale locks first (safety measure)
        releaseStaleLocks();
        
        Optional<AssetReport> existing = repository.findByNormalizedKey(normalized);
        
        if (existing.isPresent()) {
            AssetReport report = existing.get();
            
            // Check for stale lock recovery
            if (report.isProcessing() && isLockStale(report)) {
                log.warn("Detected stale lock for asset: '{}', releasing it", normalized);
                releaseLockForReport(report, Instant.now());
                report = repository.findByNormalizedKey(normalized)
                        .orElseThrow(() -> new IllegalStateException("Report disappeared after lock release"));
            }
            
            ReportFreshness freshness = freshnessEvaluator.evaluateFreshness(report);
            log.info("Report found for normalized key: '{}', freshness: {}, processing: {}", 
                    normalized, freshness, report.isProcessing());
            
            // FRESH reports don't need processing
            if (freshness == ReportFreshness.FRESH) {
                report.setLastAccessedAt(Instant.now());
                report = repository.save(report);
                log.info("Updated lastAccessedAt for FRESH report, normalized key: '{}'", normalized);
                return Optional.of(new ProcessingResult(report, freshness, false, false));
            }
            
            // STALE or EXPIRED - need to check/acquire lock
            if (report.isProcessing()) {
                log.info("Report is currently being processed by another request, normalized key: '{}'", normalized);
                return Optional.of(new ProcessingResult(report, freshness, false, true));
            }
            
            // Try to acquire lock
            Instant processingStart = Instant.now();
            int updateCount = repository.acquireProcessingLock(normalized, processingStart);
            
            if (updateCount == 0) {
                // Lock acquisition failed (race condition - another request got it)
                log.info("Failed to acquire lock (race condition), normalized key: '{}'", normalized);
                report = repository.findByNormalizedKey(normalized)
                        .orElseThrow(() -> new IllegalStateException("Report disappeared"));
                return Optional.of(new ProcessingResult(report, freshness, false, true));
            }
            
            // Lock acquired - this request becomes the processor
            log.info("Lock acquired for asset: '{}'", normalized);
            Instant lockAcquiredAt = Instant.now();
            
            try {
                // Process using AI provider
                performProcessing(report, normalized);
                
                // Release lock and update report
                Instant now = Instant.now();
                releaseLockForReport(report, now);
                
                Duration processingDuration = Duration.between(lockAcquiredAt, now);
                log.info("Processing completed for asset: '{}', duration: {} ms", 
                        normalized, processingDuration.toMillis());
                
                // Reload report to get updated state
                AssetReport updatedReport = repository.findByNormalizedKey(normalized)
                        .orElseThrow(() -> new IllegalStateException("Report disappeared after processing"));
                
                // Update lastAccessedAt
                updatedReport.setLastAccessedAt(now);
                updatedReport = repository.save(updatedReport);
                
                ReportFreshness newFreshness = freshnessEvaluator.evaluateFreshness(updatedReport);
                return Optional.of(new ProcessingResult(updatedReport, newFreshness, true, false));
                
            } catch (Exception e) {
                log.error("Error during processing for asset: '{}', releasing lock", normalized, e);
                releaseLockForReport(report, Instant.now());

                AssetReport failedReport = repository.findByNormalizedKey(normalized)
                        .orElse(report);
                
                ReportFreshness failedFreshness = freshnessEvaluator.evaluateFreshness(failedReport);
                return Optional.of(new ProcessingResult(failedReport, failedFreshness, false, false));
            }
        }
        
        // Create new report with AI analysis
        AssetReport newReport = new AssetReport();
        newReport.setAssetKey(assetKey);
        newReport.setNormalizedKey(normalized);
        newReport.setReportJson(generateReportJson(normalized));
        
        AssetReport saved = repository.save(newReport);
        log.info("Created new report for normalized key: '{}', freshness: FRESH", normalized);
        return Optional.of(new ProcessingResult(saved, ReportFreshness.FRESH, false, false));
    }

    /**
     * Refreshes a single asset report if lock can be acquired.
     * Used by scheduled jobs.
     * 
     * @param report The report to refresh
     * @return true if refresh was performed, false if skipped (locked or error)
     */
    @Transactional
    public boolean refreshReport(AssetReport report) {
        String normalizedKey = report.getNormalizedKey();
        
        // Skip if already processing
        if (report.isProcessing()) {
            log.debug("Skipping refresh for asset '{}' - already processing", normalizedKey);
            return false;
        }
        
        // Try to acquire lock
        Instant processingStart = Instant.now();
        int updateCount = repository.acquireProcessingLock(normalizedKey, processingStart);
        
        if (updateCount == 0) {
            log.debug("Skipping refresh for asset '{}' - could not acquire lock", normalizedKey);
            return false;
        }
        
        log.info("Scheduler: Lock acquired for asset '{}'", normalizedKey);
        Instant lockAcquiredAt = Instant.now();
        
        try {
            // Refresh the report using AI provider
            performRefresh(report, normalizedKey);
            
            // Release lock and update timestamp
            Instant now = Instant.now();
            releaseLockForReport(report, now);
            
            Duration refreshDuration = Duration.between(lockAcquiredAt, now);
            log.info("Scheduler: Refresh completed for asset '{}', duration: {} ms", 
                    normalizedKey, refreshDuration.toMillis());
            
            return true;
            
        } catch (Exception e) {
            log.error("Scheduler: Error during refresh for asset '{}', releasing lock", normalizedKey, e);
            releaseLockForReport(report, Instant.now());
            return false;
        }
    }

    /**
     * Performs the actual processing of the report using AI provider.
     */
    private void performProcessing(AssetReport report, String normalizedKey) {
        log.info("Processing report for asset: '{}' using AI provider", normalizedKey);
        
        try{
        // Generate AI analysis
        AssetFacts facts = new AssetFacts(normalizedKey);
        AiAnalysisResult analysis = aiProvider.analyze(facts);
        
        log.info("AI analysis generated for asset: '{}', version: {}, generated at: {}", 
                normalizedKey, analysis.analysisVersion(), analysis.generatedAt());
        
        // Convert analysis result to JSON string
        String reportJson = convertAnalysisToJson(normalizedKey, analysis);
        report.setReportJson(reportJson);
        repository.save(report);
        }
        catch(Exception e){
            log.error("AI analysis failed for asset: '{}', error: {}", normalizedKey, e.getMessage());

            String failureJson=createAiFailureJson(normalizedKey, e.getMessage());
            report.setReportJson(failureJson);
            repository.save(report);

            throw new RuntimeException("AI analysis failed", e);
        }
    }

    /**
     * Performs refresh of the report (for scheduler).
     * Updates report using AI provider and adds refresh marker.
     */
    private void performRefresh(AssetReport report, String normalizedKey) {
        log.debug("Refreshing report for asset: '{}' using AI provider (scheduler)", normalizedKey);
        try{
        // Generate AI analysis
        AssetFacts facts = new AssetFacts(normalizedKey);
        AiAnalysisResult analysis = aiProvider.analyze(facts);
        
        log.info("Scheduler: AI analysis generated for asset: '{}', version: {}", 
                normalizedKey, analysis.analysisVersion());
        
        // Convert analysis result to JSON string with refresh marker
        String reportJson = convertAnalysisToJson(normalizedKey, analysis, true);
        report.setReportJson(reportJson);
        repository.save(report);
        }
        catch(Exception e){
            log.error("Scheduler: AI analysis failed for asset: '{}', error: {}", normalizedKey, e.getMessage());
            
            String failureJson=createAiFailureJson(normalizedKey, e.getMessage());
            report.setReportJson(failureJson);
            repository.save(report);

            throw new RuntimeException("AI analysis failed", e);
        }
    }

    /**
     * Generates report JSON for a new report using AI provider.
     */
    private String generateReportJson(String normalizedKey) {
        try{
        AssetFacts facts = new AssetFacts(normalizedKey);
        AiAnalysisResult analysis = aiProvider.analyze(facts);
        log.info("AI analysis generated for new asset: '{}', version: {}", 
                normalizedKey, analysis.analysisVersion());
        return convertAnalysisToJson(normalizedKey, analysis);
        }
        catch(Exception e){

            log.error("Failed to generate report JSON for asset: '{}', error: {}", normalizedKey, e.getMessage());
            return createAiFailureJson(normalizedKey, e.getMessage());
        }
    }

    private String createAiFailureJson(String normalizedKey, String errorMessage){
        try{
            var root = objectMapper.createObjectNode();
            root.put("asset", normalizedKey);
            root.put("status", "ai_failed");
            root.put("error", errorMessage);
            root.put("timestamp", Instant.now().toString());
            return objectMapper.writeValueAsString(root);
        }
        catch(Exception e){
            log.error("Failed to create AI failure JSON", e);
            return String.format(
                "{\"asset\":\"%s\",\"status\":\"ai_failed\",\"error\":\"%s\",\"timestamp\":\"%s\"}",
                normalizedKey, errorMessage.replace("\"", "\\\""), Instant.now()
            );
        }
    }

    /**
     * Converts AI analysis result to JSON string for storage.
     */
    private String convertAnalysisToJson(String normalizedKey, AiAnalysisResult analysis) {
        return convertAnalysisToJson(normalizedKey, analysis, false);
    }

    /**
     * Converts AI analysis result to JSON string for storage.
     * 
     * @param normalizedKey The normalized asset key
     * @param analysis The AI analysis result
     * @param isRefresh Whether this is a refresh operation
     * @return JSON string representation
     */
    private String convertAnalysisToJson(String normalizedKey, AiAnalysisResult analysis, boolean isRefresh) {
        try {
            var root = objectMapper.createObjectNode();
            root.put("asset", normalizedKey);
            root.put("analysisVersion", analysis.analysisVersion());
            root.put("generatedAt", analysis.generatedAt().toString());
            
            // Add refresh marker if applicable
            if (isRefresh) {
                root.put("refreshed", true);
            }
            
            // Add payload fields
            var payloadNode = objectMapper.valueToTree(analysis.payload());
            root.setAll((com.fasterxml.jackson.databind.node.ObjectNode) payloadNode);
            
            return objectMapper.writeValueAsString(root);
        } catch (Exception e) {
            log.error("Failed to convert AI analysis to JSON for asset: '{}'", normalizedKey, e);
            // Fallback JSON
            return String.format(
                "{\"asset\":\"%s\",\"analysisVersion\":\"%s\",\"generatedAt\":\"%s\",\"error\":\"JSON conversion failed\"}",
                normalizedKey, analysis.analysisVersion(), analysis.generatedAt()
            );
        }
    }

    private void releaseLockForReport(AssetReport report, Instant lastUpdatedAt) {
        repository.releaseProcessingLock(report.getNormalizedKey(), lastUpdatedAt);
    }

    private void releaseStaleLocks() {
        Instant staleThreshold = Instant.now().minus(STALE_LOCK_THRESHOLD);
        int released = repository.releaseStaleLocks(staleThreshold);
        if (released > 0) {
            log.warn("Released {} stale processing lock(s)", released);
        }
    }

    private boolean isLockStale(AssetReport report) {
        if (!report.isProcessing() || report.getProcessingStartedAt() == null) {
            return false;
        }
        Duration age = Duration.between(report.getProcessingStartedAt(), Instant.now());
        return age.compareTo(STALE_LOCK_THRESHOLD) >= 0;
    }

    public Optional<AssetReport> findByNormalizedKey(String normalizedKey) {
        return repository.findByNormalizedKey(normalizedKey);
    }

    /**
     * Result of report processing attempt
     */
    public record ProcessingResult(
        AssetReport report,
        ReportFreshness freshness,
        boolean wasProcessed,  // true if this request performed processing
        boolean isCurrentlyProcessing  // true if another request is processing
    ) {}
}