package com.hackerrank.sample.domain.model;

import java.time.Instant;
import java.util.UUID;

public class ProductRequest {

    private final UUID requestId;
    private final String idempotencyKey;
    private final OperationType operationType;
    private final RequestStatus status;
    private final String payload;
    private final String resultPayload;
    private final String errorMessage;
    private final Instant createdAt;
    private final Instant updatedAt;

    private ProductRequest(UUID requestId, String idempotencyKey,
                           OperationType operationType, RequestStatus status,
                           String payload, String resultPayload,
                           String errorMessage, Instant createdAt, Instant updatedAt) {
        this.requestId = requestId;
        this.idempotencyKey = idempotencyKey;
        this.operationType = operationType;
        this.status = status;
        this.payload = payload;
        this.resultPayload = resultPayload;
        this.errorMessage = errorMessage;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static ProductRequest create(String idempotencyKey,
                                         OperationType operationType,
                                         String payload) {
        Instant now = Instant.now();
        return new ProductRequest(UUID.randomUUID(), idempotencyKey,
                operationType, RequestStatus.PENDING, payload,
                null, null, now, now);
    }

    public static ProductRequest reconstitute(UUID requestId, String idempotencyKey,
                                               OperationType operationType,
                                               RequestStatus status, String payload,
                                               String resultPayload, String errorMessage,
                                               Instant createdAt, Instant updatedAt) {
        return new ProductRequest(requestId, idempotencyKey, operationType,
                status, payload, resultPayload, errorMessage, createdAt, updatedAt);
    }

    public UUID getRequestId() { return requestId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public OperationType getOperationType() { return operationType; }
    public RequestStatus getStatus() { return status; }
    public String getPayload() { return payload; }
    public String getResultPayload() { return resultPayload; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
