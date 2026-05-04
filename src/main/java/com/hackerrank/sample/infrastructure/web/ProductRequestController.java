package com.hackerrank.sample.infrastructure.web;

import com.hackerrank.sample.domain.port.in.GetProductRequestUseCase;
import com.hackerrank.sample.shared.ApiResponse;
import com.hackerrank.sample.shared.dto.ProductRequestResponse;
import com.hackerrank.sample.shared.mapper.ProductRequestMapper;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/requests")
public class ProductRequestController {

    private final GetProductRequestUseCase getProductRequestUseCase;
    private final ProductRequestMapper productRequestMapper;

    public ProductRequestController(
            GetProductRequestUseCase getProductRequestUseCase,
            ProductRequestMapper productRequestMapper) {
        this.getProductRequestUseCase = getProductRequestUseCase;
        this.productRequestMapper = productRequestMapper;
    }

    @GetMapping("/{requestId}")
    public ResponseEntity<ApiResponse<ProductRequestResponse>> getById(@PathVariable String requestId) {
        var result = getProductRequestUseCase.execute(requestId);
        return ResponseEntity.ok(ApiResponse.ok(productRequestMapper.toResponse(result)));
    }
}
