package com.hackerrank.sample.domain.exception;

public class PageSizeExceededException extends DomainException {
    public PageSizeExceededException() {
        super("Page size max is 100");
    }
}
