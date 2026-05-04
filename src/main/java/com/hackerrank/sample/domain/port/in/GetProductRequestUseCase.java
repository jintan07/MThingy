package com.hackerrank.sample.domain.port.in;

import com.hackerrank.sample.domain.model.ProductRequest;

public interface GetProductRequestUseCase {
    ProductRequest execute(String requestId);
}
