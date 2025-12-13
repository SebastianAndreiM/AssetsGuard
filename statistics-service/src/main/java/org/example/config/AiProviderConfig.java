package org.example.config;

import org.example.ai.AiAnalysisProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Configuration and logging for AI provider selection.
 */
@Component
public class AiProviderConfig {

    private static final Logger log = LoggerFactory.getLogger(AiProviderConfig.class);
    private final ApplicationContext applicationContext;

    public AiProviderConfig(ApplicationContext applicationContext) {
        this.applicationContext = applicationContext;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logActiveProvider() {
        try {
            AiAnalysisProvider provider = applicationContext.getBean(AiAnalysisProvider.class);
            String providerName = provider.getClass().getSimpleName();
            log.info("=== AI Provider Active: {} ===", providerName);
        } catch (Exception e) {
            log.warn("No AI provider found in context. This may be expected if ai.provider is not set.");
        }
    }
}

