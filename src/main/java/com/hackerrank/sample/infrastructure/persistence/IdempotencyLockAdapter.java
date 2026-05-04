package com.hackerrank.sample.infrastructure.persistence;

import com.hackerrank.sample.domain.exception.IdempotencyConflictException;
import com.hackerrank.sample.domain.model.ProductRequest;
import com.hackerrank.sample.domain.port.out.IdempotencyLockPort;
import com.hackerrank.sample.domain.port.out.ProductRequestRepository;
import com.hackerrank.sample.infrastructure.persistence.entity.IdempotencyKeyJpaEntity;
import com.hackerrank.sample.infrastructure.persistence.jpa.IdempotencyKeyJpaRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Component
public class IdempotencyLockAdapter implements IdempotencyLockPort {

    private final IdempotencyKeyJpaRepository jpaRepository;
    private final ProductRequestRepository productRequestRepository;

    public IdempotencyLockAdapter(IdempotencyKeyJpaRepository jpaRepository,
                                   ProductRequestRepository productRequestRepository) {
        this.jpaRepository = jpaRepository;
        this.productRequestRepository = productRequestRepository;
    }

    @Override
    @Transactional
    public boolean tryAcquire(String key, Instant expiresAt) {
        var existing = jpaRepository.findByKeyWithLock(key);
        if (existing.isPresent()) {
            return false;
        }
        try {
            IdempotencyKeyJpaEntity entity = new IdempotencyKeyJpaEntity();
            entity.setKey(key);
            entity.setLocked(true);
            entity.setExpiresAt(expiresAt.toEpochMilli());
            jpaRepository.saveAndFlush(entity);
            return true;
        } catch (DataIntegrityViolationException e) {
            return false;
        }
    }

    @Override
    @Transactional
    public void release(String key) {
        jpaRepository.deleteById(key);
    }

    @Override
    public boolean isLocked(String key) {
        return jpaRepository.existsById(key);
    }

    @Scheduled(fixedDelay = 300000)
    @Override
    @Transactional
    public void cleanExpired() {
        long now = Instant.now().toEpochMilli();
        boolean hasMore = true;
        while (hasMore) {
            List<IdempotencyKeyJpaEntity> batch = jpaRepository.findExpiredKeys(now, PageRequest.of(0, 1000));
            if (batch.isEmpty()) {
                hasMore = false;
            } else {
                List<String> keys = batch.stream().map(IdempotencyKeyJpaEntity::getKey).toList();
                jpaRepository.deleteByKeys(keys);
                if (batch.size() < 1000) {
                    hasMore = false;
                } else {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProductRequest> findCachedResult(String idempotencyKey) {
        return productRequestRepository.findByIdempotencyKey(idempotencyKey);
    }

    @Override
    @Transactional
    public void acquireLock(String key) {
        Instant expiresAt = Instant.now().plusSeconds(300);
        if (!tryAcquire(key, expiresAt)) {
            throw new IdempotencyConflictException(key);
        }
    }
}
