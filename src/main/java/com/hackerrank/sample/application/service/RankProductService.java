package com.hackerrank.sample.application.service;

import com.hackerrank.sample.domain.port.in.RankProductUseCase;
import com.hackerrank.sample.domain.port.out.ProductRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RankProductService implements RankProductUseCase {

    private final ProductRepository productRepository;

    public RankProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Async("productTaskExecutor")
    @Override
    @Transactional
    public void recordProductView(String sku) {
        var product = productRepository.findBySku(sku);
        if (product.isEmpty()) return;

        productRepository.incrementWeight(product.get().getId());
    }
}
