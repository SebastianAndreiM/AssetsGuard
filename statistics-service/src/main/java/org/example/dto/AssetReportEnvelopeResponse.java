package org.example.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.domain.AssetReport;
import org.example.domain.ReportFreshness;

import java.time.Instant;

public record AssetReportEnvelopeResponse(
    String asset,
    ReportFreshness freshness,
    Instant generatedAt,
    JsonNode report,  // null if expired or processing
    String status,    // "ready" or "processing"
    String message    // Optional message
) {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static AssetReportEnvelopeResponse from(AssetReport report, ReportFreshness freshness) {
        try {
            JsonNode reportJson = objectMapper.readTree(report.getReportJson());
            return new AssetReportEnvelopeResponse(
                report.getNormalizedKey(),
                freshness,
                report.getLastUpdatedAt(),
                reportJson,
                "ready",
                null
            );
        } catch (Exception e) {
            // Fallback if JSON parsing fails
            JsonNode emptyJson = objectMapper.createObjectNode();
            return new AssetReportEnvelopeResponse(
                report.getNormalizedKey(),
                freshness,
                report.getLastUpdatedAt(),
                emptyJson,
                "ready",
                null
            );
        }
    }

    public static AssetReportEnvelopeResponse expired(String asset) {
        return new AssetReportEnvelopeResponse(
            asset,
            ReportFreshness.EXPIRED,
            null,
            null,
            "ready",
            null
        );
    }

    public static AssetReportEnvelopeResponse processing(String asset, ReportFreshness freshness) {
        return new AssetReportEnvelopeResponse(
            asset,
            freshness,
            null,
            null,
            "processing",
            "Report is currently being updated"
        );
    }
}