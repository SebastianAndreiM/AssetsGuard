package org.example.controller;

import org.example.domain.AssetReport;
import org.example.domain.ReportFreshness;
import org.example.domain.UserPlan;
import org.example.dto.AssetMetadataResponse;
import org.example.dto.AssetReportEnvelopeResponse;
import org.example.dto.UsageResponse;
import org.example.report.ReportAdapter;
import org.example.repository.AssetReportRepository;
import org.example.service.AssetReportService;
import org.example.service.UsageService;
import org.example.util.AssetKeyNormalizer;
import org.example.util.PlanMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/statistics")
public class StatisticsController {

    private static final Logger log = LoggerFactory.getLogger(StatisticsController.class);
    
    private final AssetReportService assetReportService;
    private final AssetReportRepository assetReportRepository;
    private final AssetKeyNormalizer normalizer;
    private final ReportAdapter reportAdapter;
    private final UsageService usageService;

    public StatisticsController(
            AssetReportService assetReportService, 
            AssetReportRepository assetReportRepository,
            AssetKeyNormalizer normalizer,
            ReportAdapter reportAdapter,
            UsageService usageService) {
        this.assetReportService = assetReportService;
        this.assetReportRepository = assetReportRepository;
        this.normalizer = normalizer;
        this.reportAdapter = reportAdapter;
        this.usageService = usageService;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health(@AuthenticationPrincipal String userId) {
        log.info("Health check requested by user ID: {}", userId);
        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "service", "statistics-service"
        ));
    }

    @GetMapping("/report")
    public ResponseEntity<AssetReportEnvelopeResponse> getReport(
            @RequestParam String asset,
            @AuthenticationPrincipal String userId,
            Authentication authentication) {
        log.info("Report requested for asset: '{}' by user ID: {}", asset, userId);
        
        // Extract user plan from JWT authorities
        UserPlan plan = PlanMapper.fromAuthorities(authentication.getAuthorities());
        log.debug("User '{}' has plan: {}", userId, plan);
        
        // Call service with quota enforcement (bypassQuota = false for user requests)
        var result = assetReportService.getOrCreateReport(asset, userId, plan, false);
        
        if (result.isEmpty()) {
            // This can happen if quota is exceeded for new reports
            String normalized = normalizer.normalize(asset);
            log.warn("Empty result for asset: '{}' (normalized: '{}') - likely quota exceeded", asset, normalized);
            return ResponseEntity.ok(AssetReportEnvelopeResponse.quotaExceeded(normalized));
        }
        
        var processingResult = result.get();
        AssetReport report = processingResult.report();
        ReportFreshness freshness = processingResult.freshness();
        boolean isProcessing = processingResult.isCurrentlyProcessing();
        boolean wasProcessed = processingResult.wasProcessed();
        boolean quotaExceeded = processingResult.quotaExceeded();
        
        log.info("Returning report for asset: '{}' (normalized: '{}'), freshness: {}, " +
                "isProcessing: {}, wasProcessed: {}, quotaExceeded: {}", 
                asset, report.getNormalizedKey(), freshness, isProcessing, wasProcessed, quotaExceeded);
        
        // Handle quota exceeded
        if (quotaExceeded) {
            log.warn("Quota exceeded for user '{}' (plan: {}), asset: '{}'", userId, plan, report.getNormalizedKey());
            return ResponseEntity.ok(AssetReportEnvelopeResponse.quotaExceeded(report.getNormalizedKey()));
        }
        
        // If another request is processing, return "processing" status
        if (isProcessing) {
            return ResponseEntity.ok(AssetReportEnvelopeResponse.processing(
                    report.getNormalizedKey(), freshness));
        }
        
        // Handle expired
        if (freshness == ReportFreshness.EXPIRED) {
            return ResponseEntity.ok(AssetReportEnvelopeResponse.expired(report.getNormalizedKey()));
        }
        
        // Return normal response (uses adapter for backward compatibility)
        AssetReportEnvelopeResponse response = AssetReportEnvelopeResponse.from(report, freshness, reportAdapter);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/assets")
    public ResponseEntity<List<AssetMetadataResponse>> listAssets(@AuthenticationPrincipal String userId) {
        log.info("Assets list requested by user ID: {}", userId);
        
        List<AssetMetadataResponse> assets = assetReportRepository.findAll().stream()
                .map(report -> new AssetMetadataResponse(
                        report.getNormalizedKey(),
                        report.getCreatedAt(),
                        report.getLastUpdatedAt(),
                        report.getLastAccessedAt()
                ))
                .toList();
        
        return ResponseEntity.ok(assets);
    }

    @GetMapping("/usage")
    public ResponseEntity<UsageResponse> getUsage(
            @AuthenticationPrincipal String userId,
            Authentication authentication) {
        log.info("Usage information requested by user ID: {}", userId);
        
        // Extract user plan from JWT authorities
        UserPlan plan = PlanMapper.fromAuthorities(authentication.getAuthorities());
        
        // Get current usage
        var usage = usageService.getCurrentUsage(userId, plan);
        
        UsageResponse response = new UsageResponse(
            plan.name(),
            usage.getPeriod().toString(),
            usage.getAiCallsUsed(),
            usage.getAiCallsLimit()
        );
        
        log.debug("Usage for user '{}' (plan: {}): {}/{}", userId, plan, usage.getAiCallsUsed(), usage.getAiCallsLimit());
        
        return ResponseEntity.ok(response);
    }
}