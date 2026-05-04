package com.hackerrank.sample.domain.port.out;

import com.hackerrank.sample.domain.model.PageRequest;
import com.hackerrank.sample.domain.model.PageResult;
import com.hackerrank.sample.domain.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductRepository {
    Optional<Product> findById(UUID id);
    Optional<Product> findBySku(String sku);
    Optional<Product> findBySkuWithLock(String sku);
    Product save(Product product);
    List<Product> findByUserId(String userId);
    PageResult<Product> findAll(PageRequest pageRequest);
    PageResult<Product> findAllActiveOrderByWeightDesc(int page, int size);
    void incrementWeight(UUID productId);
}
