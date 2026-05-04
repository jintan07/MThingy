package com.hackerrank.sample.domain.command;

import java.math.BigDecimal;

public record UpdateProductCommand(
    String idempotencyKey,
    String sku,
    String name,
    String description,
    BigDecimal price,
    Integer stock
) {}
