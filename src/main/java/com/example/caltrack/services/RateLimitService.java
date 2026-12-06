package com.example.caltrack.services;

import com.example.caltrack.exception.TooManyRequestsException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Simple fixed-window limiter backed by Redis: at most {@code maxRequests} per
 * {@code window} for a given key (for example "search:danny").
 */
@Service
@RequiredArgsConstructor
public class RateLimitService {

    private final StringRedisTemplate redis;

    public void check(String key, int maxRequests, Duration window) {
        String redisKey = "rl:" + key;

        Long count = redis.opsForValue().increment(redisKey);

        // Always make sure the counter has an expiry, even if an earlier expire() call was lost
        Long remaining = redis.getExpire(redisKey);
        if (remaining == null || remaining < 0) {
            redis.expire(redisKey, window);
        }

        if (count != null && count > maxRequests) {
            throw new TooManyRequestsException("Too many requests. Please slow down and try again shortly.");
        }
    }
}