package com.hackerrank.sample.domain.port.out;

import com.hackerrank.sample.domain.model.ProductRequest;

import java.time.Instant;
import java.util.Optional;

public interface IdempotencyLockPort {
    boolean tryAcquire(String key, Instant expiresAt);
    void release(String key);
    boolean isLocked(String key);
    void cleanExpired();
    Optional<ProductRequest> findCachedResult(String idempotencyKey);
    void acquireLock(String key);
}
