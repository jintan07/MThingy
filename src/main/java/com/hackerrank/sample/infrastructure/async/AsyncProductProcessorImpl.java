package com.hackerrank.sample.infrastructure.async;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hackerrank.sample.domain.command.CreateProductCommand;
import com.hackerrank.sample.domain.command.UpdateProductCommand;
import com.hackerrank.sample.domain.exception.ValidationException;
import com.hackerrank.sample.domain.exception.ProductNotFoundException;
import com.hackerrank.sample.domain.exception.RequestNotFoundException;
import com.hackerrank.sample.domain.model.OperationType;
import com.hackerrank.sample.domain.model.Product;
import com.hackerrank.sample.domain.model.ProductRequest;
import com.hackerrank.sample.domain.model.ProductStatus;
import com.hackerrank.sample.domain.model.RequestStatus;
import com.hackerrank.sample.domain.port.out.AsyncProductProcessor;
import com.hackerrank.sample.domain.port.out.IdempotencyLockPort;
import com.hackerrank.sample.domain.port.out.ProductRepository;
import com.hackerrank.sample.domain.port.out.ProductRequestRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Component
public class AsyncProductProcessorImpl implements AsyncProductProcessor {

    private final ProductRepository productRepository;
    private final ProductRequestRepository productRequestRepository;
    private final IdempotencyLockPort idempotencyLockPort;
    private final ObjectMapper objectMapper;

    public AsyncProductProcessorImpl(ProductRepository productRepository,
                                    ProductRequestRepository productRequestRepository,
                                    IdempotencyLockPort idempotencyLockPort,
                                    ObjectMapper objectMapper) {
        this.productRepository = productRepository;
        this.productRequestRepository = productRequestRepository;
        this.idempotencyLockPort = idempotencyLockPort;
        this.objectMapper = objectMapper;
    }

    @Async("productTaskExecutor")
    @Override
    @Transactional
    public void processCreate(UUID requestId) {
        ProductRequest request = productRequestRepository.findById(requestId)
                .orElseThrow(() -> new RequestNotFoundException(requestId.toString()));

        try {
            productRequestRepository.updateStatus(requestId, RequestStatus.PROCESSING, null, null);
        } catch (Exception e) {
            idempotencyLockPort.release(request.getIdempotencyKey());
            return;
        }

        try {
            CreateProductCommand command = objectMapper.readValue(request.getPayload(), CreateProductCommand.class);

            Product product;
            if (request.getOperationType() == OperationType.CREATE) {
                product = Product.create(command.sku(), command.name(), command.description(),
                        command.price(), command.stock(), command.userId());
            } else { // REACTIVATE
                Product existing = productRepository.findBySku(command.sku())
                        .orElseThrow(() -> new ProductNotFoundException(command.sku()));
                product = Product.reconstitute(
                        existing.getId(), existing.getSku(), existing.getName(),
                        existing.getDescription(), existing.getPrice(), existing.getStock(),
                        existing.getUserId(), ProductStatus.ACTIVE, existing.getVersion(),
                        existing.getCreatedAt(), Instant.now(), existing.getWeight()
                );
            }

            Product saved = productRepository.save(product);
            String resultPayload = serialize(saved);

            productRequestRepository.updateStatus(requestId, RequestStatus.COMPLETED, resultPayload, null);
            idempotencyLockPort.release(request.getIdempotencyKey());

        } catch (JsonProcessingException e) {
            productRequestRepository.updateStatus(requestId, RequestStatus.FAILED, null,
                "Failed to deserialize payload: " + e.getMessage());
            idempotencyLockPort.release(request.getIdempotencyKey());
        } catch (Exception e) {
            productRequestRepository.updateStatus(requestId, RequestStatus.FAILED, null, e.getMessage());
            idempotencyLockPort.release(request.getIdempotencyKey());
        }
    }

    @Async("productTaskExecutor")
    @Override
    @Transactional
    public void processUpdate(UUID requestId) {
        ProductRequest request = productRequestRepository.findById(requestId)
                .orElseThrow(() -> new RequestNotFoundException(requestId.toString()));

        try {
            productRequestRepository.updateStatus(requestId, RequestStatus.PROCESSING, null, null);
        } catch (Exception e) {
            idempotencyLockPort.release(request.getIdempotencyKey());
            return;
        }

        try {
            UpdateProductCommand command = objectMapper.readValue(request.getPayload(), UpdateProductCommand.class);

            Product existing = productRepository.findBySku(command.sku())
                    .orElseThrow(() -> new ProductNotFoundException(command.sku()));

            BigDecimal newPrice = command.price() != null ? command.price() : existing.getPrice();
            int newStock = command.stock() != null ? command.stock() : existing.getStock();
            String newName = command.name() != null ? command.name() : existing.getName();
            String newDescription = command.description() != null ? command.description() : existing.getDescription();

            Product updated = Product.reconstitute(
                    existing.getId(), existing.getSku(), newName, newDescription,
                    newPrice, newStock, existing.getUserId(),
                    existing.getStatus(), existing.getVersion(),
                    existing.getCreatedAt(), Instant.now(), existing.getWeight()
            );

            Product saved = productRepository.save(updated);
            String resultPayload = serialize(saved);

            productRequestRepository.updateStatus(requestId, RequestStatus.COMPLETED, resultPayload, null);
            idempotencyLockPort.release(request.getIdempotencyKey());

        } catch (JsonProcessingException e) {
            productRequestRepository.updateStatus(requestId, RequestStatus.FAILED, null,
                "Failed to deserialize payload: " + e.getMessage());
            idempotencyLockPort.release(request.getIdempotencyKey());
        } catch (Exception e) {
            productRequestRepository.updateStatus(requestId, RequestStatus.FAILED, null, e.getMessage());
            idempotencyLockPort.release(request.getIdempotencyKey());
        }
    }

    private String serialize(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new ValidationException("Failed to serialize payload: " + e.getMessage());
        }
    }
}
