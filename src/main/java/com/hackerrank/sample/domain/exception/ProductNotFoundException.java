package com.hackerrank.sample.domain.exception;

public class ProductNotFoundException extends DomainException {
    public ProductNotFoundException(String sku) {
        super("Product with SKU '" + sku + "' not found or inactive");
    }
}
