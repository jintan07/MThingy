package com.hackerrank.sample.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hackerrank.sample.application.service.base.BaseApplicationService;
import com.hackerrank.sample.domain.command.PauseProductCommand;
import com.hackerrank.sample.domain.exception.ValidationException;
import com.hackerrank.sample.domain.exception.ProductNotFoundException;
import com.hackerrank.sample.domain.model.OperationType;
import com.hackerrank.sample.domain.model.Product;
import com.hackerrank.sample.domain.model.ProductRequest;
import com.hackerrank.sample.domain.model.ProductStatus;
import com.hackerrank.sample.domain.model.RequestStatus;
import com.hackerrank.sample.domain.port.in.PauseProductUseCase;
import com.hackerrank.sample.domain.port.out.ProductRepository;
import com.hackerrank.sample.domain.port.out.ProductRequestRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.nio.charset.StandardCharsets;

@Service
public class PauseProductService
        extends BaseApplicationService<PauseProductCommand, ProductRequest>
        implements PauseProductUseCase {

    private final ProductRepository productRepository;
    private final ProductRequestRepository productRequestRepository;
    private final ObjectMapper objectMapper;

    public PauseProductService(ProductRepository productRepository,
                               ProductRequestRepository productRequestRepository,
                               ObjectMapper objectMapper) {
        this.productRepository = productRepository;
        this.productRequestRepository = productRequestRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void validate(PauseProductCommand command) {
        if (command == null) throw new ValidationException("command must not be null");
        if (command.sku() == null || command.sku().isBlank())
            throw new ValidationException("sku is required");
    }

    @Override
    protected ProductRequest process(PauseProductCommand command) {
        // Find product
        var product = productRepository.findBySku(command.sku())
                .orElseThrow(() -> new ProductNotFoundException(command.sku()));

        // Validate product is ACTIVE or PAUSED (not INACTIVE)
        if (product.getStatus() == ProductStatus.INACTIVE) {
            throw new ProductNotFoundException(command.sku());
        }

        // If already paused, return completed request without reprocessing
        if (product.getStatus() == ProductStatus.PAUSED) {
            ProductRequest request = createCompletedRequest(command, product);
            return productRequestRepository.save(request);
        }

        // Update product status to PAUSED
        Product paused = Product.reconstitute(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getStock(),
                product.getUserId(),
                ProductStatus.PAUSED,
                product.getVersion(),
                product.getCreatedAt(),
                product.getUpdatedAt(),
                product.getWeight()
        );
        Product saved = productRepository.save(paused);

        // Create and persist completed ProductRequest with result payload
        ProductRequest request = createCompletedRequest(command, saved);
        return productRequestRepository.save(request);
    }

    private ProductRequest createCompletedRequest(PauseProductCommand command, Product product) {
        String requestPayload = serialize(command);
        String resultPayload = serialize(product);
        UUID deterministicId = UUID.nameUUIDFromBytes(
            command.sku().getBytes(StandardCharsets.UTF_8)
        );
        String idempotencyKey = "pause-" + deterministicId;
        return ProductRequest.reconstitute(
                UUID.randomUUID(),
                idempotencyKey,
                OperationType.PAUSE,
                RequestStatus.COMPLETED,
                requestPayload,
                resultPayload,
                null,
                java.time.Instant.now(),
                java.time.Instant.now()
        );
    }

    private String serialize(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new ValidationException("Failed to serialize payload: " + e.getMessage());
        }
    }
}
