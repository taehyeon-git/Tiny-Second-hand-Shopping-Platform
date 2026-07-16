package com.tinysecondhand.marketplace.identity.provider;

import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.identity.provider", havingValue = "mock", matchIfMissing = true)
public class MockIdentityVerificationProvider implements IdentityVerificationProvider {
    @Override
    public String name() {
        return "MOCK";
    }

    @Override
    public Result verify(Long userId) {
        return new Result(true, "mock-verification-" + UUID.randomUUID());
    }
}
