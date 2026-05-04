package com.hackerrank.sample.domain.exception;

public class IdempotencyConflictException extends DomainException {
    public IdempotencyConflictException(String key) {
        super("Idempotency-Key '" + key + "' conflicts with a previous request");
    }
}
