package com.hackerrank.sample.infrastructure.ratelimit;

import java.util.concurrent.atomic.AtomicLong;

public class TokenBucket {

    private static final long BOUNDARY_GUARD_MILLIS = 10L;
    private final long capacity;
    private final long windowMillis;
    private final AtomicLong tokens;
    private final AtomicLong lastRefill;
    private final Clock clock;

    public TokenBucket(long capacity, long windowMillis, Clock clock) {
        this.capacity = capacity;
        this.windowMillis = windowMillis;
        this.tokens = new AtomicLong(capacity);
        this.lastRefill = new AtomicLong(clock.millis());
        this.clock = clock;
    }

    public boolean tryConsume() {
        refillIfNeeded();
        if (isNearWindowBoundary()) return false;
        long current;
        do {
            current = tokens.get();
            if (current <= 0) return false;
        } while (!tokens.compareAndSet(current, current - 1));
        return true;
    }

    private void refillIfNeeded() {
        long now = clock.millis();
        long last = lastRefill.get();
        if (now - last >= windowMillis) {
            if (lastRefill.compareAndSet(last, now)) {
                tokens.set(capacity);
            }
        }
    }

    private boolean isNearWindowBoundary() {
        long now = clock.millis();
        long last = lastRefill.get();
        long timeInWindow = now - last;
        return timeInWindow >= windowMillis - BOUNDARY_GUARD_MILLIS;
    }

    public long getTokens() {
        return tokens.get();
    }

    public long getWindowMillis() {
        return windowMillis;
    }

    public long getLastRefill() {
        return lastRefill.get();
    }

    public void refundToken() {
        tokens.incrementAndGet();
    }
}
