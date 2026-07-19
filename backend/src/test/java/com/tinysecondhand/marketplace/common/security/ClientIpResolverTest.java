package com.tinysecondhand.marketplace.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

class ClientIpResolverTest {
    @Test
    void ignoresSpoofedForwardedHeaderFromUntrustedClient() {
        ClientIpResolver resolver = new ClientIpResolver("127.0.0.1,172.16.0.0/12");
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("203.0.113.10");
        when(request.getHeader("X-Forwarded-For")).thenReturn("198.51.100.99");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.10");
    }

    @Test
    void acceptsForwardedAddressOnlyFromConfiguredProxy() {
        ClientIpResolver resolver = new ClientIpResolver("172.16.0.0/12");
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRemoteAddr()).thenReturn("172.20.0.8");
        when(request.getHeader("X-Forwarded-For")).thenReturn("198.51.100.25");

        assertThat(resolver.resolve(request)).isEqualTo("198.51.100.25");
    }
}
