package com.tinysecondhand.marketplace.common.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class RateLimitServiceTest {
    @SuppressWarnings("unchecked")
    @Test
    void deniesProtectedScopeWhenRedisIsUnavailable() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.increment(org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new IllegalStateException("redis unavailable"));
        RateLimitService service = new RateLimitService(redis, true, new SimpleMeterRegistry());

        assertThatThrownBy(() -> service.check("login", "subject", 5, Duration.ofMinutes(1)))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.SERVICE_UNAVAILABLE);
    }

    @SuppressWarnings("unchecked")
    @Test
    void allowsAvailabilityOrientedScopeWhenRedisIsUnavailable() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.increment(org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new IllegalStateException("redis unavailable"));
        RateLimitService service = new RateLimitService(redis, true, new SimpleMeterRegistry());

        assertThatCode(() -> service.check("chat", "subject", 5, Duration.ofMinutes(1)))
                .doesNotThrowAnyException();
    }
}
