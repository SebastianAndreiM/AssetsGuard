package org.example.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

/**
 * Mock AI provider that returns deterministic fake data.
 * Used when AI engine is not connected yet.
 * 
 * Activated when: ai.provider=mock
 */
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "mock")
public class MockAiAnalysisProvider implements AiAnalysisProvider {

    private static final Logger log = LoggerFactory.getLogger(MockAiAnalysisProvider.class);
    private static final String ANALYSIS_VERSION = "1.0.0-mock";

    @Override
    public AiAnalysisResult analyze(AssetFacts facts) {
        log.info("Mock AI: Analyzing asset '{}' (collected at: {})", 
                facts.normalizedAssetKey(), facts.collectedAt());
        
        // Deterministic mock payload (no randomness)
        Map<String, Object> payload = Map.of(
            "status", "mock",
            "risk_score", 42,
            "note", "AI engine not connected yet"
        );
        
        AiAnalysisResult result = new AiAnalysisResult(
            ANALYSIS_VERSION,
            Instant.now(),
            payload
        );
        
        log.info("Mock AI: Analysis completed for asset '{}'", facts.normalizedAssetKey());
        return result;
    }
}

