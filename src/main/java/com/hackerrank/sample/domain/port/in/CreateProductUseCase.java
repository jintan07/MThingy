package com.hackerrank.sample.domain.port.in;

import com.hackerrank.sample.domain.command.CreateProductCommand;
import com.hackerrank.sample.domain.model.ProductRequest;

public interface CreateProductUseCase {
    ProductRequest execute(CreateProductCommand command);
}
