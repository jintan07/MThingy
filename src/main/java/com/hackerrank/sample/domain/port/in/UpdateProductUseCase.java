package com.hackerrank.sample.domain.port.in;

import com.hackerrank.sample.domain.command.UpdateProductCommand;
import com.hackerrank.sample.domain.model.ProductRequest;

public interface UpdateProductUseCase {
    ProductRequest execute(UpdateProductCommand command);
}
