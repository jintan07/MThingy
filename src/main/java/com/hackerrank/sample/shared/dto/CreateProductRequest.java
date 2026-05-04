package com.hackerrank.sample.shared.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record CreateProductRequest(
    @NotBlank(message = "field 'sku' is required")
    String sku,

    @NotBlank(message = "field 'name' is required")
    String name,

    String description,

    @NotNull(message = "field 'price' is required")
    @PositiveOrZero(message = "field 'price' must be >= 0")
    BigDecimal price,

    @NotNull(message = "field 'stock' is required")
    @PositiveOrZero(message = "field 'stock' must be >= 0")
    Integer stock,

    @NotBlank(message = "field 'userId' is required")
    String userId
) {}
