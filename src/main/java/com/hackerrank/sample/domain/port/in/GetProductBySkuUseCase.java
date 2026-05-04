package com.hackerrank.sample.domain.port.in;

import com.hackerrank.sample.domain.model.Product;

public interface GetProductBySkuUseCase {
    Product execute(String sku);
}
