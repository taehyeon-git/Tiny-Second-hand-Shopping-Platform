package com.tinysecondhand.marketplace.common.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

@Component
public class ClientIpResolver {
    private static final Pattern IP_LITERAL = Pattern.compile("^[0-9A-Fa-f:.]+$");
    private final List<IpAddressMatcher> trustedProxies;

    public ClientIpResolver(
            @Value("${app.proxy.trusted-addresses:127.0.0.1,::1,172.16.0.0/12}")
            String trustedAddresses) {
        this.trustedProxies = Arrays.stream(trustedAddresses.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(IpAddressMatcher::new)
                .toList();
    }

    public String resolve(HttpServletRequest request) {
        String remoteAddress = request.getRemoteAddr();
        if (!isTrusted(remoteAddress)) {
            return remoteAddress;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null) {
            return remoteAddress;
        }
        String candidate = forwarded.split(",", 2)[0].trim();
        return IP_LITERAL.matcher(candidate).matches() && candidate.length() <= 45
                ? candidate
                : remoteAddress;
    }

    private boolean isTrusted(String address) {
        if (address == null || address.isBlank()) {
            return false;
        }
        return trustedProxies.stream().anyMatch(matcher -> matcher.matches(address));
    }
}
