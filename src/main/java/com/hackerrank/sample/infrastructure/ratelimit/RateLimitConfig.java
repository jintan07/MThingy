package com.hackerrank.sample.infrastructure.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties("ratelimit")
public class RateLimitConfig {

    private long perSecond = 100;
    private long perMinute = 3000;

    public long getPerSecond() {
        return perSecond;
    }

    public void setPerSecond(long perSecond) {
        this.perSecond = perSecond;
    }

    public long getPerMinute() {
        return perMinute;
    }

    public void setPerMinute(long perMinute) {
        this.perMinute = perMinute;
    }
}
