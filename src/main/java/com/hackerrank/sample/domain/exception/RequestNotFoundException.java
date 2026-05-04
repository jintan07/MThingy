package com.hackerrank.sample.domain.exception;

public class RequestNotFoundException extends DomainException {
    public RequestNotFoundException(String requestId) {
        super("Request with id '" + requestId + "' not found");
    }
}
