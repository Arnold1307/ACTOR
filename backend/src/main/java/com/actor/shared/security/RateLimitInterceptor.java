package com.actor.shared.security;

import com.actor.shared.exception.RateLimitExceededException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RateLimitInterceptor.class);
    private static final int MAX_REQUESTS_PER_MINUTE = 5;

    private final Map<UUID, long[]> requestTimestamps = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UUID userId)) {
            return true;
        }

        long now = System.currentTimeMillis();
        long windowStart = now - 60_000;

        long[] timestamps = requestTimestamps.computeIfAbsent(userId, k -> new long[MAX_REQUESTS_PER_MINUTE]);

        synchronized (timestamps) {
            int count = 0;
            for (int i = 0; i < timestamps.length; i++) {
                if (timestamps[i] > windowStart) {
                    count++;
                }
            }

            if (count >= MAX_REQUESTS_PER_MINUTE) {
                log.warn("Rate limit exceeded for user {}", userId);
                throw new RateLimitExceededException("Too many requests — max " + MAX_REQUESTS_PER_MINUTE + " per minute");
            }

            // Shift array and add current timestamp
            for (int i = timestamps.length - 1; i > 0; i--) {
                timestamps[i] = timestamps[i - 1];
            }
            timestamps[0] = now;
        }

        return true;
    }
}