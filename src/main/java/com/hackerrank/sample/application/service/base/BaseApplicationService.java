package com.hackerrank.sample.application.service.base;

import org.springframework.transaction.annotation.Transactional;

public abstract class BaseApplicationService<C, R> {
    @Transactional
    public final R execute(C command) {
        validate(command);
        R result = process(command);
        postProcess(result);
        return result;
    }

    protected abstract void validate(C command);
    protected abstract R process(C command);
    protected void postProcess(R result) {}
}
