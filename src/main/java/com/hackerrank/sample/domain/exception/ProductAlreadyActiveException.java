package com.hackerrank.sample.domain.exception;

public class ProductAlreadyActiveException extends DomainException {
    public ProductAlreadyActiveException(String sku) {
        super("Product with SKU '" + sku + "' is already active");
    }
}
