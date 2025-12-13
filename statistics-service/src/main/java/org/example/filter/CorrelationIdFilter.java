package org.example.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Filter to add correlation ID (X-Request-Id) to requests and MDC context.
 * Also adds userId to MDC if authenticated.
 */
@Component
@Order(1)
public class CorrelationIdFilter extends OncePerRequestFilter {

    private static final String CORRELATION_ID_HEADER = "X-Request-Id";
    private static final String MDC_REQUEST_ID_KEY = "requestId";
    private static final String MDC_USER_ID_KEY = "userId";
    private static final String MDC_SERVICE_KEY = "service";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        // Get or generate correlation ID
        String correlationId = request.getHeader(CORRELATION_ID_HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        // Add to response header
        response.setHeader(CORRELATION_ID_HEADER, correlationId);

        // Add to MDC for logging
        MDC.put(MDC_REQUEST_ID_KEY, correlationId);
        MDC.put(MDC_SERVICE_KEY, "statistics-service");

        // Add userId if authenticated
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.isAuthenticated() 
                    && !"anonymousUser".equals(authentication.getPrincipal())) {
                String userId = authentication.getName();
                if (userId != null && !userId.isBlank()) {
                    MDC.put(MDC_USER_ID_KEY, userId);
                }
            }
        } catch (Exception e) {
            // Ignore - not authenticated
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            // Clean up MDC
            MDC.clear();
        }
    }
}

