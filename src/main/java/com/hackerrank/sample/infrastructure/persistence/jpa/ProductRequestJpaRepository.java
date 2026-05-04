package com.hackerrank.sample.infrastructure.persistence.jpa;

import com.hackerrank.sample.infrastructure.persistence.entity.ProductRequestJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProductRequestJpaRepository extends JpaRepository<ProductRequestJpaEntity, String> {

    @Query("SELECT r FROM ProductRequestJpaEntity r WHERE r.idempotencyKey = :idempotencyKey")
    Optional<ProductRequestJpaEntity> findByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

    @Modifying
    @Query("UPDATE ProductRequestJpaEntity r SET r.status = :status, " +
           "r.resultPayload = :resultPayload, r.errorMessage = :errorMessage, " +
           "r.updatedAt = :updatedAt WHERE r.requestId = :requestId")
    int updateStatus(@Param("requestId") String requestId,
                     @Param("status") String status,
                     @Param("resultPayload") String resultPayload,
                     @Param("errorMessage") String errorMessage,
                     @Param("updatedAt") Long updatedAt);
}
