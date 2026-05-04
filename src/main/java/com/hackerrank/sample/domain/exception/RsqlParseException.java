package com.hackerrank.sample.domain.exception;

public class RsqlParseException extends DomainException {
    public RsqlParseException(String filter) {
        super("Invalid RSQL filter: " + filter);
    }
}
