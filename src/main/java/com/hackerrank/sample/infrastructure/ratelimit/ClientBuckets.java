package com.hackerrank.sample.infrastructure.ratelimit;

public class ClientBuckets {

    private final TokenBucket perSecondBucket;
    private final TokenBucket perMinuteBucket;
    private volatile long lastAccessMillis;
    private final Clock clock;

    public ClientBuckets(long perSecond, long perMinute, Clock clock) {
        this.clock = clock;
        this.perSecondBucket = new TokenBucket(perSecond, 1_000L, clock);
        this.perMinuteBucket = new TokenBucket(perMinute, 60_000L, clock);
        this.lastAccessMillis = clock.millis();
    }

    public boolean tryConsume() {
        lastAccessMillis = clock.millis();
        if (!perSecondBucket.tryConsume()) return false;
        if (!perMinuteBucket.tryConsume()) {
            perSecondBucket.refundToken();
            return false;
        }
        return true;
    }

    public long getLastAccessMillis() {
        return lastAccessMillis;
    }

    public long getRemainingPerSecond() {
        return perSecondBucket.getTokens();
    }

    public long getRemainingPerMinute() {
        return perMinuteBucket.getTokens();
    }

    public long getSecondWindowReset() {
        return perSecondBucket.getLastRefill() + 1_000L;
    }
}
