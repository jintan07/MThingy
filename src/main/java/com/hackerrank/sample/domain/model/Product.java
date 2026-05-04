package com.hackerrank.sample.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public class Product {

    private final UUID id;
    private final String sku;
    private final String name;
    private final String description;
    private final BigDecimal price;
    private final int stock;
    private final String userId;
    private final ProductStatus status;
    private final Long version;
    private final Instant createdAt;
    private final Instant updatedAt;
    private int weight;

    private Product(UUID id, String sku, String name, String description,
                    BigDecimal price, int stock, String userId,
                    ProductStatus status, Long version,
                    Instant createdAt, Instant updatedAt, int weight) {
        this.id = id;
        this.sku = sku;
        this.name = name;
        this.description = description;
        this.price = price;
        this.stock = stock;
        this.userId = userId;
        this.status = status;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.weight = weight;
    }

    public static Product create(String sku, String name, String description,
                                  BigDecimal price, int stock, String userId) {
        if (stock < 0) throw new IllegalArgumentException("stock must be >= 0");
        Instant now = Instant.now();
        return new Product(UUID.randomUUID(), sku, name, description,
                price, stock, userId, ProductStatus.ACTIVE, 0L, now, now, 0);
    }

    public static Product reconstitute(UUID id, String sku, String name,
                                        String description, BigDecimal price,
                                        int stock, String userId,
                                        ProductStatus status, Long version,
                                        Instant createdAt, Instant updatedAt, int weight) {
        return new Product(id, sku, name, description, price, stock,
                userId, status, version, createdAt, updatedAt, weight);
    }

    public UUID getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
    public String getUserId() { return userId; }
    public ProductStatus getStatus() { return status; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public int getWeight() { return weight; }
    public void setWeight(int weight) { this.weight = weight; }
}
