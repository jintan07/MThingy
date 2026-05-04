package com.hackerrank.sample.domain.command;

import java.math.BigDecimal;

public record CreateProductCommand(
    String idempotencyKey,
    String sku,
    String name,
    String description,
    BigDecimal price,
    Integer stock,
    String userId
) {}
