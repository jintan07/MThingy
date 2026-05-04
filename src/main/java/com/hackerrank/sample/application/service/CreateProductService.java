package com.hackerrank.sample.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hackerrank.sample.application.service.base.BaseApplicationService;
import com.hackerrank.sample.domain.command.CreateProductCommand;
import com.hackerrank.sample.domain.exception.ValidationException;
import com.hackerrank.sample.domain.exception.IdempotencyConflictException;
import com.hackerrank.sample.domain.exception.ProductAlreadyActiveException;
import com.hackerrank.sample.domain.model.OperationType;
import com.hackerrank.sample.domain.model.Product;
import com.hackerrank.sample.domain.model.ProductRequest;
import com.hackerrank.sample.domain.model.ProductStatus;
import com.hackerrank.sample.domain.port.in.CreateProductUseCase;
import com.hackerrank.sample.domain.port.out.AsyncProductProcessor;
import com.hackerrank.sample.domain.port.out.IdempotencyLockPort;
import com.hackerrank.sample.domain.port.out.ProductRepository;
import com.hackerrank.sample.domain.port.out.ProductRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class CreateProductService
        extends BaseApplicationService<CreateProductCommand, ProductRequest>
        implements CreateProductUseCase {

    private final ProductRepository productRepository;
    private final ProductRequestRepository productRequestRepository;
    private final IdempotencyLockPort idempotencyLockPort;
    private final AsyncProductProcessor asyncProductProcessor;
    private final ObjectMapper objectMapper;

    public CreateProductService(ProductRepository productRepository,
                                ProductRequestRepository productRequestRepository,
                                IdempotencyLockPort idempotencyLockPort,
                                AsyncProductProcessor asyncProductProcessor,
                                ObjectMapper objectMapper) {
        this.productRepository = productRepository;
        this.productRequestRepository = productRequestRepository;
        this.idempotencyLockPort = idempotencyLockPort;
        this.asyncProductProcessor = asyncProductProcessor;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void validate(CreateProductCommand command) {
        if (command == null) throw new ValidationException("command must not be null");
        if (command.idempotencyKey() == null || command.idempotencyKey().isBlank())
            throw new ValidationException("idempotencyKey is required");
        if (command.sku() == null || command.sku().isBlank())
            throw new ValidationException("sku is required");
        if (command.price() != null && command.price().compareTo(BigDecimal.ZERO) < 0)
            throw new ValidationException("price must be >= 0");
        if (command.stock() != null && command.stock() < 0)
            throw new ValidationException("stock must be >= 0");
    }

    @Override
    protected ProductRequest process(CreateProductCommand command) {
        // 1. Check idempotency cache
        var cached = productRequestRepository.findByIdempotencyKey(command.idempotencyKey());
        if (cached.isPresent()) return cached.get();

        // 2. Acquire lock
        Instant expiresAt = Instant.now().plusSeconds(300);
        if (!idempotencyLockPort.tryAcquire(command.idempotencyKey(), expiresAt)) {
            throw new IdempotencyConflictException(command.idempotencyKey());
        }

        // 3. Check if product exists
        OperationType operationType;
        var existing = productRepository.findBySku(command.sku());
        if (existing.isPresent()) {
            if (existing.get().getStatus() == ProductStatus.ACTIVE) {
                throw new ProductAlreadyActiveException(command.sku());
            }
            operationType = OperationType.REACTIVATE;
        } else {
            operationType = OperationType.CREATE;
        }

        // 4-5. Create ProductRequest
        String payload = serialize(command);
        ProductRequest request = ProductRequest.create(command.idempotencyKey(), operationType, payload);
        ProductRequest saved = productRequestRepository.save(request);

        // 6. Dispatch async after transaction commits
        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    asyncProductProcessor.processCreate(saved.getRequestId());
                }
            }
        );

        return saved;
    }

    private String serialize(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new ValidationException("Failed to serialize payload: " + e.getMessage());
        }
    }
}
