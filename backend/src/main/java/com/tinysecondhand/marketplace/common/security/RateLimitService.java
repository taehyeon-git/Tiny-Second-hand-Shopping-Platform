package com.tinysecondhand.marketplace.common.security;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import java.time.Duration;
import java.util.Set;
import io.micrometer.core.instrument.MeterRegistry;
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
    private final MeterRegistry meters;
    private static final Set<String> FAIL_CLOSED_SCOPES = Set.of(
            "login", "password-reset", "payment");

    public RateLimitService(
            StringRedisTemplate redis,
            @Value("${app.rate-limit.enabled:true}") boolean enabled,
            MeterRegistry meters) {
        this.redis = redis;
        this.enabled = enabled;
        this.meters = meters;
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
            String policy = FAIL_CLOSED_SCOPES.contains(scope) ? "closed" : "open";
            meters.counter("tiny_market_rate_limit_backend_failures", "scope", scope, "policy", policy)
                    .increment();
            if (FAIL_CLOSED_SCOPES.contains(scope)) {
                log.error("Rate limit backend unavailable; protected request denied for scope={}", scope);
                throw new BusinessException(
                        ErrorCode.SERVICE_UNAVAILABLE,
                        "요청 보호 서비스를 사용할 수 없습니다. 잠시 후 다시 시도해 주세요.");
            }
            log.warn("Rate limit backend unavailable; request allowed for non-critical scope={}", scope);
        }
    }
}
