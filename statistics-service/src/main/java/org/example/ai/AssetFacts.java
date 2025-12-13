package org.example.ai;

import java.time.Instant;

/**
 * Structured facts about an asset for AI analysis.
 * This will expand later with more fields.
 */
public record AssetFacts(
    String normalizedAssetKey,
    Instant collectedAt
) {
    public AssetFacts(String normalizedAssetKey) {
        this(normalizedAssetKey, Instant.now());
    }
}

