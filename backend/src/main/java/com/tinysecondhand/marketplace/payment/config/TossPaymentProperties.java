package com.tinysecondhand.marketplace.payment.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.payment.toss")
public class TossPaymentProperties {
    private String clientKey = "";
    private String secretKey = "";
    private String apiBaseUrl = "https://api.tosspayments.com";
    private String successUrl = "";
    private String failUrl = "";
    private Duration connectTimeout = Duration.ofSeconds(3);
    private Duration requestTimeout = Duration.ofSeconds(7);
    private Duration orderExpiresIn = Duration.ofMinutes(10);
    private int maxResponseBytes = 1_048_576;
    private boolean allowTestStubEndpoint;

    public String getClientKey() { return clientKey; }
    public void setClientKey(String clientKey) { this.clientKey = clientKey == null ? "" : clientKey.trim(); }
    public String getSecretKey() { return secretKey; }
    public void setSecretKey(String secretKey) { this.secretKey = secretKey == null ? "" : secretKey.trim(); }
    public String getApiBaseUrl() { return apiBaseUrl; }
    public void setApiBaseUrl(String apiBaseUrl) { this.apiBaseUrl = apiBaseUrl; }
    public String getSuccessUrl() { return successUrl; }
    public void setSuccessUrl(String successUrl) { this.successUrl = successUrl == null ? "" : successUrl.trim(); }
    public String getFailUrl() { return failUrl; }
    public void setFailUrl(String failUrl) { this.failUrl = failUrl == null ? "" : failUrl.trim(); }
    public Duration getConnectTimeout() { return connectTimeout; }
    public void setConnectTimeout(Duration connectTimeout) { this.connectTimeout = connectTimeout; }
    public Duration getRequestTimeout() { return requestTimeout; }
    public void setRequestTimeout(Duration requestTimeout) { this.requestTimeout = requestTimeout; }
    public Duration getOrderExpiresIn() { return orderExpiresIn; }
    public void setOrderExpiresIn(Duration orderExpiresIn) { this.orderExpiresIn = orderExpiresIn; }
    public int getMaxResponseBytes() { return maxResponseBytes; }
    public void setMaxResponseBytes(int maxResponseBytes) { this.maxResponseBytes = maxResponseBytes; }
    public boolean isAllowTestStubEndpoint() { return allowTestStubEndpoint; }
    public void setAllowTestStubEndpoint(boolean allowTestStubEndpoint) {
        this.allowTestStubEndpoint = allowTestStubEndpoint;
    }
}
