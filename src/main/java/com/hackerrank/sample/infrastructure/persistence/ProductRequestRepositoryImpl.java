package com.hackerrank.sample.infrastructure.persistence;

import com.hackerrank.sample.domain.model.ProductRequest;
import com.hackerrank.sample.domain.model.RequestStatus;
import com.hackerrank.sample.domain.port.out.ProductRequestRepository;
import com.hackerrank.sample.infrastructure.persistence.jpa.ProductRequestJpaRepository;
import com.hackerrank.sample.infrastructure.persistence.mapper.ProductRequestEntityMapper;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ProductRequestRepositoryImpl implements ProductRequestRepository {

    private final ProductRequestJpaRepository jpaRepository;
    private final ProductRequestEntityMapper mapper;

    public ProductRequestRepositoryImpl(ProductRequestJpaRepository jpaRepository,
                                         ProductRequestEntityMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public Optional<ProductRequest> findByIdempotencyKey(String idempotencyKey) {
        return jpaRepository.findByIdempotencyKey(idempotencyKey).map(mapper::toDomain);
    }

    @Override
    public ProductRequest save(ProductRequest request) {
        return mapper.toDomain(jpaRepository.save(mapper.toJpa(request)));
    }

    @Override
    public Optional<ProductRequest> findById(UUID requestId) {
        return jpaRepository.findById(requestId.toString()).map(mapper::toDomain);
    }

    @Override
    @Transactional
    public void updateStatus(UUID requestId, RequestStatus status,
                              String resultPayload, String errorMessage) {
        int rowsAffected = jpaRepository.updateStatus(
                requestId.toString(),
                status.name(),
                resultPayload,
                errorMessage,
                Instant.now().toEpochMilli()
        );
        if (rowsAffected < 1) {
            throw new EmptyResultDataAccessException(
                "ProductRequest with id " + requestId + " not found", 1);
        }
    }
}
