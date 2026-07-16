package com.tinysecondhand.marketplace.identity.provider;

public interface IdentityVerificationProvider {
    String name();
    Result verify(Long userId);

    record Result(boolean verified, String providerReference) {}
}
