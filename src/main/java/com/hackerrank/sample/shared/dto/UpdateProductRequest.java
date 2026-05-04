package com.hackerrank.sample.shared.dto;

import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record UpdateProductRequest(
    String name,
    String description,

    @PositiveOrZero(message = "field 'price' must be >= 0")
    BigDecimal price,

    @PositiveOrZero(message = "field 'stock' must be >= 0")
    Integer stock
) {}
