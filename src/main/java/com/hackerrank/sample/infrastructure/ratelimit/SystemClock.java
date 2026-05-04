package com.hackerrank.sample.infrastructure.ratelimit;

import org.springframework.stereotype.Component;

@Component
public class SystemClock implements Clock {
    @Override
    public long millis() {
        return System.currentTimeMillis();
    }
}
