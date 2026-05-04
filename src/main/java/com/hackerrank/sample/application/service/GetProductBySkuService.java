package com.hackerrank.sample.application.service;

import com.hackerrank.sample.application.service.base.BaseApplicationService;
import com.hackerrank.sample.domain.command.GetProductBySkuQuery;
import com.hackerrank.sample.domain.exception.ValidationException;
import com.hackerrank.sample.domain.exception.ProductNotFoundException;
import com.hackerrank.sample.domain.model.Product;
import com.hackerrank.sample.domain.port.in.GetProductBySkuUseCase;
import com.hackerrank.sample.domain.port.in.RankProductUseCase;
import com.hackerrank.sample.domain.port.out.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Transactional
public class GetProductBySkuService
        extends BaseApplicationService<GetProductBySkuQuery, Product>
        implements GetProductBySkuUseCase {

    private final ProductRepository productRepository;
    private final RankProductUseCase rankProductUseCase;

    public GetProductBySkuService(ProductRepository productRepository,
                                  RankProductUseCase rankProductUseCase) {
        this.productRepository = productRepository;
        this.rankProductUseCase = rankProductUseCase;
    }

    @Override
    public Product execute(String sku) {
        return super.execute(new GetProductBySkuQuery(sku));
    }

    @Override
    protected void validate(GetProductBySkuQuery command) {
        if (command == null) throw new ValidationException("command must not be null");
        if (command.sku() == null || command.sku().isBlank())
            throw new ValidationException("sku is required");
    }

    @Override
    protected Product process(GetProductBySkuQuery command) {
        var product = productRepository.findBySku(command.sku())
                .orElseThrow(() -> new ProductNotFoundException(command.sku()));

        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    rankProductUseCase.recordProductView(command.sku());
                }
            }
        );

        return product;
    }
}
