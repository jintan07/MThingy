package com.hackerrank.sample.shared.dto;

import com.hackerrank.sample.domain.model.ProductStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductResponse(
    UUID id,
    String sku,
    String name,
    String description,
    BigDecimal price,
    Integer stock,
    String userId,
    ProductStatus status,
    Instant createdAt,
    Instant updatedAt
) {}
