package org.example.dto;

/**
 * Response for usage information endpoint.
 */
public record UsageResponse(
    String plan,           // e.g., "STARTER", "PROFESSIONAL", "ENTERPRISE"
    String period,         // e.g., "2025-01"
    Integer used,          // Number of AI calls used this period
    Integer limit          // Monthly limit (Integer.MAX_VALUE for unlimited)
) {}

