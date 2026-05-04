package com.hackerrank.sample.infrastructure.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hackerrank.sample.shared.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Order(-100)
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitConfig config;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final ConcurrentHashMap<String, ClientBuckets> buckets = new ConcurrentHashMap<>();

    public RateLimitFilter(RateLimitConfig config, ObjectMapper objectMapper, Clock clock) {
        this.config = config;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String clientKey = resolveClientKey(request);
        ClientBuckets clientBuckets = buckets.computeIfAbsent(
            clientKey, k -> new ClientBuckets(config.getPerSecond(), config.getPerMinute(), clock)
        );

        if (!clientBuckets.tryConsume()) {
            long retryAfter = (clientBuckets.getSecondWindowReset() - clock.millis()) / 1000;
            response.setStatus(429);
            response.setContentType("application/json");
            response.setHeader("Retry-After", String.valueOf(Math.max(1, retryAfter)));
            response.setHeader("X-RateLimit-Limit-Second", String.valueOf(config.getPerSecond()));
            response.setHeader("X-RateLimit-Limit-Minute", String.valueOf(config.getPerMinute()));
            response.setHeader("X-RateLimit-Remaining-Second", String.valueOf(clientBuckets.getRemainingPerSecond()));
            response.setHeader("X-RateLimit-Remaining-Minute", String.valueOf(clientBuckets.getRemainingPerMinute()));
            objectMapper.writeValue(response.getWriter(), ApiResponse.error("Rate limit exceeded"));
            return;
        }

        response.setHeader("X-RateLimit-Remaining-Second", String.valueOf(clientBuckets.getRemainingPerSecond()));
        response.setHeader("X-RateLimit-Remaining-Minute", String.valueOf(clientBuckets.getRemainingPerMinute()));
        chain.doFilter(request, response);
    }

    private String resolveClientKey(HttpServletRequest request) {
        String apiKey = request.getHeader("X-Api-Key");
        if (apiKey != null && !apiKey.isBlank()) {
            return "key:" + apiKey;
        }
        return "ip:" + request.getRemoteAddr();
    }

    @Scheduled(fixedDelay = 300_000)
    public void evictInactiveBuckets() {
        long cutoff = clock.millis() - 120_000;
        buckets.entrySet().removeIf(e -> e.getValue().getLastAccessMillis() < cutoff);
    }
}
