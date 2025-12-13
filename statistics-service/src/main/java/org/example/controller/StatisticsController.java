package org.example.controller;

import org.example.domain.AssetReport;
import org.example.domain.ReportFreshness;
import org.example.dto.AssetMetadataResponse;
import org.example.dto.AssetReportEnvelopeResponse;
import org.example.repository.AssetReportRepository;
import org.example.service.AssetReportService;
import org.example.util.AssetKeyNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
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

    public StatisticsController(
            AssetReportService assetReportService, 
            AssetReportRepository assetReportRepository,
            AssetKeyNormalizer normalizer) {
        this.assetReportService = assetReportService;
        this.assetReportRepository = assetReportRepository;
        this.normalizer = normalizer;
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
            @AuthenticationPrincipal String userId) {
        log.info("Report requested for asset: '{}' by user ID: {}", asset, userId);
        
        var result = assetReportService.getOrCreateReport(asset);
        
        if (result.isEmpty()) {
            // This shouldn't happen, but handle it gracefully
            String normalized = normalizer.normalize(asset);
            log.warn("Unexpected empty result for asset: '{}' (normalized: '{}')", asset, normalized);
            return ResponseEntity.ok(AssetReportEnvelopeResponse.expired(normalized));
        }
        
        var processingResult = result.get();
        AssetReport report = processingResult.report();
        ReportFreshness freshness = processingResult.freshness();
        boolean isProcessing = processingResult.isCurrentlyProcessing();
        boolean wasProcessed = processingResult.wasProcessed();
        
        log.info("Returning report for asset: '{}' (normalized: '{}'), freshness: {}, " +
                "isProcessing: {}, wasProcessed: {}", 
                asset, report.getNormalizedKey(), freshness, isProcessing, wasProcessed);
        
        // If another request is processing, return "processing" status
        if (isProcessing) {
            return ResponseEntity.ok(AssetReportEnvelopeResponse.processing(
                    report.getNormalizedKey(), freshness));
        }
        
        // Handle expired
        if (freshness == ReportFreshness.EXPIRED) {
            return ResponseEntity.ok(AssetReportEnvelopeResponse.expired(report.getNormalizedKey()));
        }
        
        // Return normal response
        AssetReportEnvelopeResponse response = AssetReportEnvelopeResponse.from(report, freshness);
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
}