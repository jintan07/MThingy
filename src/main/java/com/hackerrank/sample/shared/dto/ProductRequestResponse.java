package com.hackerrank.sample.shared.dto;

import com.hackerrank.sample.domain.model.OperationType;
import com.hackerrank.sample.domain.model.RequestStatus;
import java.time.Instant;
import java.util.UUID;

public record ProductRequestResponse(
    UUID requestId,
    OperationType operationType,
    RequestStatus status,
    String resultPayload,
    String errorMessage,
    Instant createdAt,
    Instant updatedAt
) {}
