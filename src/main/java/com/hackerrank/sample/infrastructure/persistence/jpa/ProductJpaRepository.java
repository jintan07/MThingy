package com.hackerrank.sample.infrastructure.persistence.jpa;

import com.hackerrank.sample.infrastructure.persistence.entity.ProductJpaEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductJpaRepository
        extends JpaRepository<ProductJpaEntity, String>,
                JpaSpecificationExecutor<ProductJpaEntity> {

    Optional<ProductJpaEntity> findBySku(String sku);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT p FROM ProductJpaEntity p WHERE p.sku = :sku")
    Optional<ProductJpaEntity> findBySkuWithLock(@Param("sku") String sku);

    List<ProductJpaEntity> findByUserId(String userId);

    @Query("SELECT p FROM ProductJpaEntity p WHERE p.status = 'ACTIVE' ORDER BY p.weight DESC")
    Page<ProductJpaEntity> findAllActiveOrderByWeightDesc(Pageable pageable);

    @Modifying
    @Query("UPDATE ProductJpaEntity p SET p.weight = p.weight + 1 WHERE p.id = :productId")
    void incrementWeight(@Param("productId") String productId);
}
