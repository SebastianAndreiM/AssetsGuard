package org.example.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

@ConfigurationProperties(prefix = "ai.engine")
@Validated
public class AiEngineProperties {
    @NotBlank(message = "AI Engine base URL is required")
    private String baseUrl="http://localhost:8090";

    @Positive(message = "Timeout must be positive")
    private int timeoutSeconds=10;

    @Positive(message = "Max retries must be positive")
    private int maxRetries=3;

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }
    public void setTimeoutSeconds(int timeoutSeconds){
        this.timeoutSeconds = timeoutSeconds;
    }
    public void setMaxRetries(int maxRetries){
        this.maxRetries = maxRetries;
    }
    public int getMaxRetries(){
        return maxRetries;
    }
}
