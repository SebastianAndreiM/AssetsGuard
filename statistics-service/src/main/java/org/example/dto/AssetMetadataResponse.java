package org.example.dto;

import java.time.Instant;

public record AssetMetadataResponse(
    String asset,
    Instant createdAt,
    Instant lastUpdatedAt,
    Instant lastAccessedAt
) {}