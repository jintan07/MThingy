package com.hackerrank.sample.shared.mapper;

import com.hackerrank.sample.domain.model.ProductRequest;
import com.hackerrank.sample.shared.dto.ProductRequestResponse;
import org.springframework.stereotype.Component;

@Component
public class ProductRequestMapper {

    public ProductRequestResponse toResponse(ProductRequest request) {
        return new ProductRequestResponse(
            request.getRequestId(),
            request.getOperationType(),
            request.getStatus(),
            request.getResultPayload(),
            request.getErrorMessage(),
            request.getCreatedAt(),
            request.getUpdatedAt()
        );
    }
}
