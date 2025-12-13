package org.example.ai;

import java.time.Instant;
import java.util.Map;

/**
 * Result of AI analysis.
 * The payload matches future AI JSON without binding to specific AI vendors.
 */
public record AiAnalysisResult(
    String analysisVersion,
    Instant generatedAt,
    Map<String, Object> payload
) {
}

