package org.example.service;

import org.example.domain.AssetReport;
import org.example.domain.ReportFreshness;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class FreshnessEvaluator {

    private static final Duration FRESH_THRESHOLD = Duration.ofHours(1);
    private static final Duration STALE_THRESHOLD = Duration.ofHours(24);

    /**
     * Evaluates the freshness of an asset report.
     * 
     * Rules:
     * - EXPIRED: lastAccessedAt is >= 24 hours old (highest priority)
     * - FRESH: lastUpdatedAt is < 1 hour old
     * - STALE: lastUpdatedAt is >= 1 hour but < 24 hours old
     * 
     * @param report The asset report to evaluate
     * @return The freshness status
     */
    public ReportFreshness evaluateFreshness(AssetReport report) {
        Instant now = Instant.now();
        
        // Check EXPIRED first (highest priority)
        Duration timeSinceLastAccess = Duration.between(report.getLastAccessedAt(), now);
        if (timeSinceLastAccess.compareTo(STALE_THRESHOLD) >= 0) {
            return ReportFreshness.EXPIRED;
        }
        
        // Check FRESH vs STALE based on lastUpdatedAt
        Duration timeSinceLastUpdate = Duration.between(report.getLastUpdatedAt(), now);
        if (timeSinceLastUpdate.compareTo(FRESH_THRESHOLD) < 0) {
            return ReportFreshness.FRESH;
        } else {
            return ReportFreshness.STALE;
        }
    }
}
