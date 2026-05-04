package com.hackerrank.sample.infrastructure.persistence;

import com.hackerrank.sample.domain.model.PageResult;
import com.hackerrank.sample.domain.model.Product;
import com.hackerrank.sample.domain.port.out.ProductRepository;
import com.hackerrank.sample.infrastructure.persistence.jpa.ProductJpaRepository;
import com.hackerrank.sample.infrastructure.persistence.mapper.ProductEntityMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ProductRepositoryImpl implements ProductRepository {

    private final ProductJpaRepository jpaRepository;
    private final ProductEntityMapper mapper;

    public ProductRepositoryImpl(ProductJpaRepository jpaRepository, ProductEntityMapper mapper) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
    }

    @Override
    public Optional<Product> findById(UUID id) {
        return jpaRepository.findById(id.toString()).map(mapper::toDomain);
    }

    @Override
    public Optional<Product> findBySku(String sku) {
        return jpaRepository.findBySku(sku).map(mapper::toDomain);
    }

    @Override
    public Optional<Product> findBySkuWithLock(String sku) {
        return jpaRepository.findBySkuWithLock(sku).map(mapper::toDomain);
    }

    @Override
    public Product save(Product product) {
        return mapper.toDomain(jpaRepository.save(mapper.toJpa(product)));
    }

    @Override
    public List<Product> findByUserId(String userId) {
        return jpaRepository.findByUserId(userId).stream()
                .map(mapper::toDomain)
                .toList();
    }

    @Override
    public PageResult<Product> findAll(com.hackerrank.sample.domain.model.PageRequest pageRequest) {
        org.springframework.data.domain.PageRequest springPage =
                org.springframework.data.domain.PageRequest.of(
                        pageRequest.getPage(), pageRequest.getSize());
        Page<Product> page = jpaRepository.findAll(springPage).map(mapper::toDomain);
        return new PageResult<>(
                page.getContent(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.getNumber(),
                page.getSize()
        );
    }

    @Override
    public PageResult<Product> findAllActiveOrderByWeightDesc(int page, int size) {
        org.springframework.data.domain.PageRequest pageable =
                org.springframework.data.domain.PageRequest.of(page, size);
        Page<Product> result = jpaRepository.findAllActiveOrderByWeightDesc(pageable)
                .map(mapper::toDomain);
        return new PageResult<>(
                result.getContent(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.getNumber(),
                result.getSize()
        );
    }

    @Override
    @Transactional
    public void incrementWeight(UUID productId) {
        jpaRepository.incrementWeight(productId.toString());
    }
}
