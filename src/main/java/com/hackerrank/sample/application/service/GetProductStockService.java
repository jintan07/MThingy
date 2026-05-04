package com.hackerrank.sample.application.service;

import com.hackerrank.sample.application.service.base.BaseApplicationService;
import com.hackerrank.sample.domain.command.FindAllProductsCommand;
import com.hackerrank.sample.domain.exception.ValidationException;
import com.hackerrank.sample.domain.model.PageRequest;
import com.hackerrank.sample.domain.model.PageResult;
import com.hackerrank.sample.domain.model.Product;
import com.hackerrank.sample.domain.port.in.GetProductStockUseCase;
import com.hackerrank.sample.domain.port.in.RankProductUseCase;
import com.hackerrank.sample.domain.port.out.ProductRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Transactional
public class GetProductStockService
        extends BaseApplicationService<FindAllProductsCommand, Page<Product>>
        implements GetProductStockUseCase {

    private final ProductRepository productRepository;
    private final RankProductUseCase rankProductUseCase;
    private static final int MAX_PAGE_SIZE = 100;

    public GetProductStockService(ProductRepository productRepository,
                                  RankProductUseCase rankProductUseCase) {
        this.productRepository = productRepository;
        this.rankProductUseCase = rankProductUseCase;
    }

    @Override
    protected void validate(FindAllProductsCommand command) {
        if (command == null) throw new ValidationException("command must not be null");
        if (command.pageable() != null && command.pageable().getPageSize() > MAX_PAGE_SIZE) {
            throw new ValidationException("page size must not exceed " + MAX_PAGE_SIZE);
        }
    }

    @Override
    protected Page<Product> process(FindAllProductsCommand command) {
        Pageable pageable = command.pageable() != null ? command.pageable()
                : org.springframework.data.domain.PageRequest.of(0, 10);
        PageRequest pageRequest = new PageRequest(
                command.filter(),
                pageable.getPageNumber(),
                pageable.getPageSize()
        );
        PageResult<Product> result = productRepository.findAll(pageRequest);
        Page<Product> page = new PageImpl<>(result.getContent(), pageable, result.getTotalElements());

        TransactionSynchronizationManager.registerSynchronization(
            new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    result.getContent().forEach(product ->
                        rankProductUseCase.recordProductView(product.getSku())
                    );
                }
            }
        );

        return page;
    }
}
