package com.hackerrank.sample.infrastructure.persistence.mapper;

import com.hackerrank.sample.domain.model.Product;
import com.hackerrank.sample.domain.model.ProductStatus;
import com.hackerrank.sample.infrastructure.persistence.entity.ProductJpaEntity;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class ProductEntityMapper {

    public Product toDomain(ProductJpaEntity entity) {
        return Product.reconstitute(
                UUID.fromString(entity.getId()),
                entity.getSku(),
                entity.getName(),
                entity.getDescription(),
                entity.getPrice(),
                entity.getStock(),
                entity.getUserId(),
                ProductStatus.valueOf(entity.getStatus()),
                entity.getVersion(),
                Instant.ofEpochMilli(entity.getCreatedAt()),
                Instant.ofEpochMilli(entity.getUpdatedAt()),
                entity.getWeight()
        );
    }

    public ProductJpaEntity toJpa(Product domain) {
        ProductJpaEntity entity = new ProductJpaEntity();
        entity.setId(domain.getId().toString());
        entity.setSku(domain.getSku());
        entity.setName(domain.getName());
        entity.setDescription(domain.getDescription());
        entity.setPrice(domain.getPrice());
        entity.setStock(domain.getStock());
        entity.setUserId(domain.getUserId());
        entity.setStatus(domain.getStatus().name());
        entity.setVersion(domain.getVersion());
        entity.setCreatedAt(domain.getCreatedAt().toEpochMilli());
        entity.setUpdatedAt(domain.getUpdatedAt().toEpochMilli());
        entity.setWeight(domain.getWeight());
        return entity;
    }
}
