package com.hackerrank.sample.domain.port.out;

import java.util.UUID;

public interface AsyncProductProcessor {
    void processCreate(UUID requestId);
    void processUpdate(UUID requestId);
}
