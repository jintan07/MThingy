package com.hackerrank.sample.domain.port.in;

import com.hackerrank.sample.domain.command.FindAllProductsCommand;
import com.hackerrank.sample.domain.model.Product;
import org.springframework.data.domain.Page;

public interface GetProductStockUseCase {
    Page<Product> execute(FindAllProductsCommand command);
}
