package org.example.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.domain.AssetReport;

import java.time.Instant;

public record AssetReportResponse(
    String id,
    String assetKey,
    String normalizedKey,
    JsonNode report,
    Instant createdAt,
    Instant lastUpdatedAt,
    Instant lastAccessedAt
) {
    public static AssetReportResponse from(AssetReport report) {
        ObjectMapper mapper = new ObjectMapper();
        try {
            JsonNode reportJson = mapper.readTree(report.getReportJson());
            return new AssetReportResponse(
                report.getId().toString(),
                report.getAssetKey(),
                report.getNormalizedKey(),
                reportJson,
                report.getCreatedAt(),
                report.getLastUpdatedAt(),
                report.getLastAccessedAt()
            );
        } catch (Exception e) {
            // Fallback if JSON parsing fails
            JsonNode emptyJson = mapper.createObjectNode();
            return new AssetReportResponse(
                report.getId().toString(),
                report.getAssetKey(),
                report.getNormalizedKey(),
                emptyJson,
                report.getCreatedAt(),
                report.getLastUpdatedAt(),
                report.getLastAccessedAt()
            );
        }
    }
}