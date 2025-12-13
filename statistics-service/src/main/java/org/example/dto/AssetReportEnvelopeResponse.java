package org.example.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.example.domain.AssetReport;
import org.example.domain.ReportFreshness;
import org.example.report.ReportAdapter;
import org.example.report.ReportEnvelope;

import java.time.Instant;

/**
 * Stable API response format for asset reports.
 * 
 * Format:
 * {
 *   "asset": "bitcoin",
 *   "freshness": "FRESH",
 *   "facts": { ... },
 *   "analysis": {
 *     "meta": { ... },
 *     "data": { ... }
 *   },
 *   "generatedAt": "..."
 * }
 */
public record AssetReportEnvelopeResponse(
    String asset,
    ReportFreshness freshness,
    JsonNode facts,      // Facts snapshot (opaque for now)
    JsonNode analysis,   // Analysis envelope (meta + data), null if expired/processing
    Instant generatedAt,
    String status,       // "ready" or "processing"
    String message       // Optional message
) {
    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static AssetReportEnvelopeResponse from(AssetReport report, ReportFreshness freshness, ReportAdapter adapter) {
        try {
            // Adapt stored report to envelope format (handles legacy formats)
            ReportEnvelope envelope = adapter.adaptStored(report);
            
            // Build stable API response
            ObjectNode analysisNode = objectMapper.createObjectNode();
            
            // Add meta
            ObjectNode metaNode = objectMapper.createObjectNode();
            metaNode.put("analysis_version", envelope.meta().analysisVersion());
            if (envelope.meta().aiModel() != null) {
                metaNode.put("ai_model", envelope.meta().aiModel());
            }
            metaNode.put("generated_at", envelope.meta().generatedAt().toString());
            metaNode.put("schema_revision", envelope.meta().schemaRevision());
            analysisNode.set("meta", metaNode);
            
            // Add data
            analysisNode.set("data", envelope.data());
            
            // Build facts (opaque for now, can be expanded later)
            ObjectNode factsNode = objectMapper.createObjectNode();
            factsNode.put("normalized_asset_key", report.getNormalizedKey());
            factsNode.put("collected_at", report.getLastUpdatedAt().toString());
            
            // Use analysisGeneratedAt if available, otherwise lastUpdatedAt
            Instant generatedAt = report.getAnalysisGeneratedAt() != null 
                    ? report.getAnalysisGeneratedAt() 
                    : report.getLastUpdatedAt();
            
            return new AssetReportEnvelopeResponse(
                report.getNormalizedKey(),
                freshness,
                factsNode,
                analysisNode,
                generatedAt,
                "ready",
                null
            );
        } catch (Exception e) {
            // Fallback if parsing fails
            ObjectNode emptyFacts = objectMapper.createObjectNode();
            ObjectNode emptyAnalysis = objectMapper.createObjectNode();
            return new AssetReportEnvelopeResponse(
                report.getNormalizedKey(),
                freshness,
                emptyFacts,
                emptyAnalysis,
                report.getLastUpdatedAt(),
                "ready",
                "Report data could not be parsed"
            );
        }
    }

    public static AssetReportEnvelopeResponse expired(String asset) {
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode emptyFacts = mapper.createObjectNode();
        emptyFacts.put("normalized_asset_key", asset);
        
        return new AssetReportEnvelopeResponse(
            asset,
            ReportFreshness.EXPIRED,
            emptyFacts,
            null,  // No analysis for expired reports
            null,
            "ready",
            null
        );
    }

    public static AssetReportEnvelopeResponse processing(String asset, ReportFreshness freshness) {
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode emptyFacts = mapper.createObjectNode();
        emptyFacts.put("normalized_asset_key", asset);
        
        return new AssetReportEnvelopeResponse(
            asset,
            freshness,
            emptyFacts,
            null,  // No analysis while processing
            null,
            "processing",
            "Report is currently being updated"
        );
    }

    public static AssetReportEnvelopeResponse quotaExceeded(String asset) {
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode emptyFacts = mapper.createObjectNode();
        emptyFacts.put("normalized_asset_key", asset);
        
        return new AssetReportEnvelopeResponse(
            asset,
            ReportFreshness.EXPIRED,  // Use EXPIRED to indicate stale data
            emptyFacts,
            null,  // No analysis when quota exceeded
            null,
            "quota_exceeded",
            "Monthly AI analysis limit reached"
        );
    }
}