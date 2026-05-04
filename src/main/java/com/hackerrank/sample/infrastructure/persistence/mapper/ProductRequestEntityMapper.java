package com.hackerrank.sample.infrastructure.persistence.mapper;

import com.hackerrank.sample.domain.model.OperationType;
import com.hackerrank.sample.domain.model.ProductRequest;
import com.hackerrank.sample.domain.model.RequestStatus;
import com.hackerrank.sample.infrastructure.persistence.entity.ProductRequestJpaEntity;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class ProductRequestEntityMapper {

    public ProductRequest toDomain(ProductRequestJpaEntity entity) {
        return ProductRequest.reconstitute(
                UUID.fromString(entity.getRequestId()),
                entity.getIdempotencyKey(),
                OperationType.valueOf(entity.getOperationType()),
                RequestStatus.valueOf(entity.getStatus()),
                entity.getPayload(),
                entity.getResultPayload(),
                entity.getErrorMessage(),
                Instant.ofEpochMilli(entity.getCreatedAt()),
                Instant.ofEpochMilli(entity.getUpdatedAt())
        );
    }

    public ProductRequestJpaEntity toJpa(ProductRequest domain) {
        ProductRequestJpaEntity entity = new ProductRequestJpaEntity();
        entity.setRequestId(domain.getRequestId().toString());
        entity.setIdempotencyKey(domain.getIdempotencyKey());
        entity.setOperationType(domain.getOperationType().name());
        entity.setStatus(domain.getStatus().name());
        entity.setPayload(domain.getPayload());
        entity.setResultPayload(domain.getResultPayload());
        entity.setErrorMessage(domain.getErrorMessage());
        entity.setCreatedAt(domain.getCreatedAt().toEpochMilli());
        entity.setUpdatedAt(domain.getUpdatedAt().toEpochMilli());
        return entity;
    }
}
