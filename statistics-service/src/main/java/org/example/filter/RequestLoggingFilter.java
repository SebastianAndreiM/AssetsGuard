package org.example.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

/**
 * Filter to log HTTP request/response with timing information.
 * Does not log sensitive data (tokens, passwords).
 */
@Component
@Order(2)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        // Skip actuator endpoints to reduce noise
        String path = request.getRequestURI();
        if (path.startsWith("/actuator")) {
            filterChain.doFilter(request, response);
            return;
        }

        Instant startTime = Instant.now();

        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = java.time.Duration.between(startTime, Instant.now()).toMillis();
            int status = response.getStatus();

            // Add to MDC for structured logging
            MDC.put("method", request.getMethod());
            MDC.put("path", path);
            MDC.put("status", String.valueOf(status));
            MDC.put("duration_ms", String.valueOf(durationMs));

            // Log request/response
            log.info("HTTP {} {} - Status: {}, Duration: {}ms", 
                    request.getMethod(), path, status, durationMs);
        }
    }
}

