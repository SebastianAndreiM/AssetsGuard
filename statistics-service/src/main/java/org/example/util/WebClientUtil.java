package org.example.util;

import org.slf4j.MDC;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import reactor.core.publisher.Mono;

/**
 * Utility for WebClient to propagate correlation ID.
 */
public class WebClientUtil {

    private static final String CORRELATION_ID_HEADER = "X-Request-Id";

    /**
     * Exchange filter function that adds correlation ID to outbound requests.
     */
    public static ExchangeFilterFunction correlationIdFilter() {
        return ExchangeFilterFunction.ofRequestProcessor(request -> {
            String correlationId = MDC.get("requestId");
            if (correlationId != null && !correlationId.isBlank()) {
                return Mono.just(ClientRequest.from(request)
                        .header(CORRELATION_ID_HEADER, correlationId)
                        .build());
            }
            return Mono.just(request);
        });
    }
}

