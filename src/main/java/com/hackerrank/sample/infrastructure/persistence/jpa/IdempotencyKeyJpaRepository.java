package com.hackerrank.sample.infrastructure.persistence.jpa;

import com.hackerrank.sample.infrastructure.persistence.entity.IdempotencyKeyJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IdempotencyKeyJpaRepository extends JpaRepository<IdempotencyKeyJpaEntity, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT k FROM IdempotencyKeyJpaEntity k WHERE k.key = :key")
    Optional<IdempotencyKeyJpaEntity> findByKeyWithLock(@Param("key") String key);

    @Query("SELECT k FROM IdempotencyKeyJpaEntity k WHERE k.expiresAt < :now")
    List<IdempotencyKeyJpaEntity> findExpiredKeys(@Param("now") Long now, Pageable pageable);

    @Modifying
    @Query("DELETE FROM IdempotencyKeyJpaEntity k WHERE k.key IN :keys")
    void deleteByKeys(@Param("keys") List<String> keys);
}
