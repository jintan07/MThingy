package com.hackerrank.sample.domain.port.out;

import com.hackerrank.sample.domain.model.ProductRequest;
import com.hackerrank.sample.domain.model.RequestStatus;

import java.util.Optional;
import java.util.UUID;

public interface ProductRequestRepository {
    Optional<ProductRequest> findByIdempotencyKey(String idempotencyKey);
    ProductRequest save(ProductRequest request);
    Optional<ProductRequest> findById(UUID requestId);
    void updateStatus(UUID requestId, RequestStatus status,
                      String resultPayload, String errorMessage);
}
