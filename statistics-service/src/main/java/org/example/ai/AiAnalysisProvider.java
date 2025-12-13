package org.example.ai;

/**
 * Abstraction layer for AI analysis providers.
 * 
 * This interface ensures:
 * - No dependency on specific AI SDKs
 * - Easy swapping of providers via configuration
 * - Clean separation of concerns
 */
public interface AiAnalysisProvider {
    
    /**
     * Analyzes asset facts and returns structured analysis result.
     * 
     * @param facts Structured facts about the asset
     * @return Analysis result with version, timestamp, and payload
     */
    AiAnalysisResult analyze(AssetFacts facts);
}

