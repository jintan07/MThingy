package com.hackerrank.sample.domain.port.in;

import com.hackerrank.sample.domain.command.PauseProductCommand;
import com.hackerrank.sample.domain.model.ProductRequest;

public interface PauseProductUseCase {
    ProductRequest execute(PauseProductCommand command);
}
