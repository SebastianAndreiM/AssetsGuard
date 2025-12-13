package org.example.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.example.config.AiEngineProperties;
import org.example.util.WebClientUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * HTTP-based AI provider that calls ai-engine microservice.
 * Includes circuit breaker, retry, and timeout protection.
 * 
 * Activated when: ai.provider=http
 */
@Component
@ConditionalOnProperty(name = "ai.provider", havingValue = "http")
public class HttpAiAnalysisProvider implements AiAnalysisProvider {

    private static final Logger log = LoggerFactory.getLogger(HttpAiAnalysisProvider.class);
    
    private final WebClient webClient;
    private final AiEngineProperties properties;
    private final ObjectMapper objectMapper;

    public HttpAiAnalysisProvider(AiEngineProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        
        this.webClient = WebClient.builder()
                .baseUrl(properties.getBaseUrl())
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .filter(WebClientUtil.correlationIdFilter())
                .build();
        
        log.info("HttpAiAnalysisProvider initialized with base URL: {}", properties.getBaseUrl());
    }

    @Override
    @CircuitBreaker(name = "ai-engine", fallbackMethod = "analyzeFallback")
    @Retry(name = "ai-engine")
    public AiAnalysisResult analyze(AssetFacts facts) {
        String assetKey = facts.normalizedAssetKey();
        Instant startTime = Instant.now();
        
        log.info("HTTP AI: Starting analysis for asset '{}'", assetKey);
        
        try {
            // Build request payload
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("asset", assetKey);
            
            Map<String, Object> factsMap = new HashMap<>();
            factsMap.put("normalized_asset_key", facts.normalizedAssetKey());
            factsMap.put("collected_at", facts.collectedAt().toString());
            requestBody.put("facts", factsMap);
            
            // Call AI engine with timeout and retry
            String responseJson = webClient.post()
                    .uri("/analyze")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                    .retryWhen(reactor.util.retry.Retry.fixedDelay(properties.getMaxRetries(), Duration.ofMillis(500))
                            .filter(throwable -> {
                                // Only retry on network/timeout errors or 5xx, not on 4xx
                                if (throwable instanceof WebClientResponseException e) {
                                    HttpStatus status = HttpStatus.resolve(e.getStatusCode().value());
                                    return status != null && status.is5xxServerError();
                                }
                                return true; // Retry on timeouts and network errors
                            }))
                    .block();
            
            if (responseJson == null || responseJson.isBlank()) {
                throw new RuntimeException("Empty response from AI engine");
            }
            
            // Parse and validate response
            JsonNode responseNode = objectMapper.readTree(responseJson);
            
            // Validate required fields
            validateAiResponse(responseNode, assetKey);
            
            // Extract analysis version and generated_at
            String analysisVersion = responseNode.has("analysis_version") 
                    ? responseNode.get("analysis_version").asText() 
                    : "v3";
            
            String generatedAtStr = responseNode.has("generated_at") 
                    ? responseNode.get("generated_at").asText() 
                    : Instant.now().toString();
            
            // Parse ISO 8601 timestamp (handle with or without Z)
            Instant generatedAt;
            try {
                if (generatedAtStr.endsWith("Z")) {
                    generatedAt = Instant.parse(generatedAtStr);
                } else {
                    generatedAt = Instant.parse(generatedAtStr + "Z");
                }
            } catch (Exception e) {
                log.warn("Failed to parse generated_at '{}', using current time", generatedAtStr);
                generatedAt = Instant.now();
            }
            
            // Convert entire response to payload map
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = objectMapper.convertValue(responseNode, Map.class);
            
            Duration duration = Duration.between(startTime, Instant.now());
            log.info("HTTP AI: Analysis completed for asset '{}' in {}ms, version: {}", 
                    assetKey, duration.toMillis(), analysisVersion);
            
            return new AiAnalysisResult(analysisVersion, generatedAt, payload);
            
        } catch (WebClientResponseException e) {
            Duration duration = Duration.between(startTime, Instant.now());
            HttpStatus status = HttpStatus.resolve(e.getStatusCode().value());
            if (status != null && status.is4xxClientError()) {
                log.error("HTTP AI: Client error for asset '{}' after {}ms - HTTP {}: {}", 
                        assetKey, duration.toMillis(), e.getStatusCode(), e.getResponseBodyAsString());
                throw new RuntimeException("AI engine returned client error: " + e.getStatusCode(), e);
            } else {
                log.error("HTTP AI: Server error for asset '{}' after {}ms - HTTP {}: {}", 
                        assetKey, duration.toMillis(), e.getStatusCode(), e.getResponseBodyAsString());
                throw new RuntimeException("AI engine returned server error: " + e.getStatusCode(), e);
            }
            
        } catch (Exception e) {
            // Check if it's a timeout exception (reactor wraps it)
            if (e.getMessage() != null && (e.getMessage().contains("timeout") || e.getMessage().contains("Timeout"))) {
                Duration duration = Duration.between(startTime, Instant.now());
                log.error("HTTP AI: Timeout for asset '{}' after {}ms", assetKey, duration.toMillis());
                throw new RuntimeException("AI engine request timed out after " + properties.getTimeoutSeconds() + " seconds", e);
            }
            Duration duration = Duration.between(startTime, Instant.now());
            log.error("HTTP AI: Analysis failed for asset '{}' after {}ms", assetKey, duration.toMillis(), e);
            throw new RuntimeException("AI analysis failed: " + e.getMessage(), e);
        }
    }

    /**
     * Fallback method when circuit breaker is open or service unavailable.
     */
    public AiAnalysisResult analyzeFallback(AssetFacts facts, Exception e) {
        String assetKey = facts.normalizedAssetKey();
        
        if (e instanceof CallNotPermittedException) {
            log.warn("HTTP AI: Circuit breaker is OPEN for asset '{}', returning fallback", assetKey);
        } else {
            log.warn("HTTP AI: Fallback triggered for asset '{}' due to: {}", assetKey, e.getMessage());
        }
        
        // Return fallback result indicating AI is unavailable
        Map<String, Object> fallbackPayload = new HashMap<>();
        fallbackPayload.put("project_name", assetKey);
        fallbackPayload.put("status", "ai_unavailable");
        fallbackPayload.put("error", "AI service is currently unavailable");
        fallbackPayload.put("is_valid_asset", false);
        
        return new AiAnalysisResult("v3", Instant.now(), fallbackPayload);
    }
    
    /**
     * Validates AI response contains required fields.
     * 
     * @param responseNode Parsed JSON response
     * @param assetKey Asset key for error messages
     * @throws RuntimeException if validation fails
     */
    private void validateAiResponse(JsonNode responseNode, String assetKey) {
        if (!responseNode.has("project_name")) {
            throw new RuntimeException("AI response missing required field: project_name");
        }
        
        // For valid assets, check required fields
        if (responseNode.has("is_valid_asset") && responseNode.get("is_valid_asset").asBoolean()) {
            if (!responseNode.has("final_score")) {
                throw new RuntimeException("AI response missing required field: final_score");
            }
            if (!responseNode.has("verdict")) {
                throw new RuntimeException("AI response missing required field: verdict");
            }
            if (!responseNode.has("score_breakdown")) {
                throw new RuntimeException("AI response missing required field: score_breakdown");
            }
            if (!responseNode.has("probabilities")) {
                throw new RuntimeException("AI response missing required field: probabilities");
            }
        }
    }
}
