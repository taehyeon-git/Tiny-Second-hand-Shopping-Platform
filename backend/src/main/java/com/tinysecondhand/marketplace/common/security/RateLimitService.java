package com.tinysecondhand.marketplace.common.security;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class RateLimitService {
    private static final Logger log = LoggerFactory.getLogger(RateLimitService.class);
    private final StringRedisTemplate redis;
    private final boolean enabled;

    public RateLimitService(
            StringRedisTemplate redis,
            @Value("${app.rate-limit.enabled:true}") boolean enabled) {
        this.redis = redis;
        this.enabled = enabled;
    }

    public void check(String scope, String subject, int limit, Duration window) {
        if (!enabled) {
            return;
        }
        String safeSubject = Integer.toHexString(subject == null ? 0 : subject.hashCode());
        String key = "tiny-market:rate:" + scope + ":" + safeSubject;
        try {
            Long count = redis.opsForValue().increment(key);
            if (count != null && count == 1) {
                redis.expire(key, window);
            }
            if (count != null && count > limit) {
                throw new BusinessException(ErrorCode.RATE_LIMITED);
            }
        } catch (BusinessException exception) {
            throw exception;
        } catch (RuntimeException unavailable) {
            log.warn("Rate limit backend unavailable; request allowed for scope={}", scope);
        }
    }
}
