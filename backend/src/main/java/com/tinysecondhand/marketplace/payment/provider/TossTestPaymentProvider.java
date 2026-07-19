package com.tinysecondhand.marketplace.payment.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tinysecondhand.marketplace.payment.config.TossPaymentProperties;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;

@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "toss-test")
public class TossTestPaymentProvider implements PaymentProvider {
    private final TossPaymentProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String authorization;
    private final String apiBaseUrl;

    @Autowired
    public TossTestPaymentProvider(TossPaymentProperties properties, ObjectMapper objectMapper) {
        this(
                properties,
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(nonNullDuration(properties.getConnectTimeout(), Duration.ofSeconds(3)))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build());
    }

    TossTestPaymentProvider(
            TossPaymentProperties properties,
            ObjectMapper objectMapper,
            HttpClient httpClient) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.authorization = "Basic " + Base64.getEncoder().encodeToString(
                (properties.getSecretKey() + ":").getBytes(StandardCharsets.UTF_8));
        this.apiBaseUrl = properties.getApiBaseUrl().replaceAll("/+$", "");
    }

    @Override
    public String name() {
        return "TOSS_TEST";
    }

    @Override
    public boolean requiresBrowserAuthentication() {
        return true;
    }

    @Override
    public PaymentResult createPayment(Long transactionId, long amount, String idempotencyKey) {
        throw new PaymentProviderException("Toss payments must start in the browser.", false);
    }

    @Override
    public PaymentResult confirmPayment(String providerPaymentId, long amount) {
        throw new PaymentProviderException("A Toss order ID is required for confirmation.", false);
    }

    @Override
    public PaymentResult confirmPayment(
            String providerPaymentId,
            String providerOrderId,
            long amount,
            String idempotencyKey) {
        try {
            JsonNode response = execute(
                    "POST",
                    "/v1/payments/confirm",
                    Map.of(
                            "paymentKey", providerPaymentId,
                            "orderId", providerOrderId,
                            "amount", amount),
                    idempotencyKey);
            return verifiedResult(response, providerPaymentId, providerOrderId, amount, "DONE", "PAID");
        } catch (PaymentProviderException exception) {
            if (!exception.isIndeterminate()) {
                throw exception;
            }
            try {
                PaymentResult queried = getPaymentStatus(providerPaymentId);
                if (queried.success()
                        && "PAID".equals(queried.status())
                        && providerOrderId.equals(queried.providerOrderId())
                        && Long.valueOf(amount).equals(queried.totalAmount())) {
                    return queried;
                }
            } catch (PaymentProviderException ignored) {
                // The original indeterminate error is safer and contains no provider payload.
            }
            throw exception;
        }
    }

    @Override
    public PaymentResult cancelPayment(String providerPaymentId, String reason) {
        JsonNode response = cancel(providerPaymentId, reason, cancellationKey("cancel", providerPaymentId));
        return verifiedCancellation(response, providerPaymentId, "CANCELLED");
    }

    @Override
    public PaymentResult refundPayment(String providerPaymentId, long amount, String reason) {
        JsonNode response = cancel(providerPaymentId, reason, cancellationKey("refund", providerPaymentId));
        PaymentResult result = verifiedCancellation(response, providerPaymentId, "REFUNDED");
        if (!Long.valueOf(amount).equals(result.totalAmount())) {
            throw contractMismatch();
        }
        return result;
    }

    @Override
    public PaymentResult getPaymentStatus(String providerPaymentId) {
        JsonNode response = execute(
                "GET",
                "/v1/payments/" + UriUtils.encodePathSegment(providerPaymentId, StandardCharsets.UTF_8),
                null,
                null);
        String responsePaymentKey = text(response, "paymentKey");
        String orderId = text(response, "orderId");
        String tossStatus = text(response, "status");
        Long totalAmount = longValue(response, "totalAmount");
        if (!providerPaymentId.equals(responsePaymentKey)
                || orderId == null
                || tossStatus == null
                || totalAmount == null) {
            throw contractMismatch();
        }
        return new PaymentResult(
                true,
                responsePaymentKey,
                canonicalStatus(tossStatus),
                null,
                orderId,
                totalAmount);
    }

    private JsonNode cancel(String providerPaymentId, String reason, String idempotencyKey) {
        String safeReason = reason == null || reason.isBlank() ? "거래 취소" : reason.trim();
        if (safeReason.length() > 200) {
            safeReason = safeReason.substring(0, 200);
        }
        return execute(
                "POST",
                "/v1/payments/" + UriUtils.encodePathSegment(providerPaymentId, StandardCharsets.UTF_8)
                        + "/cancel",
                Map.of("cancelReason", safeReason),
                idempotencyKey);
    }

    private PaymentResult verifiedResult(
            JsonNode response,
            String expectedPaymentKey,
            String expectedOrderId,
            long expectedAmount,
            String expectedTossStatus,
            String canonicalStatus) {
        String paymentKey = text(response, "paymentKey");
        String orderId = text(response, "orderId");
        String status = text(response, "status");
        Long totalAmount = longValue(response, "totalAmount");
        if (!expectedPaymentKey.equals(paymentKey)
                || !expectedOrderId.equals(orderId)
                || !expectedTossStatus.equals(status)
                || !Long.valueOf(expectedAmount).equals(totalAmount)) {
            throw contractMismatch();
        }
        return new PaymentResult(
                true, paymentKey, canonicalStatus, null, orderId, totalAmount);
    }

    private PaymentResult verifiedCancellation(
            JsonNode response,
            String expectedPaymentKey,
            String canonicalStatus) {
        String paymentKey = text(response, "paymentKey");
        String orderId = text(response, "orderId");
        String status = text(response, "status");
        Long totalAmount = longValue(response, "totalAmount");
        if (!expectedPaymentKey.equals(paymentKey)
                || !"CANCELED".equals(status)
                || orderId == null
                || totalAmount == null) {
            throw contractMismatch();
        }
        return new PaymentResult(
                true, paymentKey, canonicalStatus, null, orderId, totalAmount);
    }

    private JsonNode execute(
            String method,
            String path,
            Object body,
            String idempotencyKey) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(apiBaseUrl + path))
                    .timeout(nonNullDuration(properties.getRequestTimeout(), Duration.ofSeconds(7)))
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
            if (idempotencyKey != null) {
                builder.header("Idempotency-Key", idempotencyKey);
            }
            if ("POST".equals(method)) {
                builder.header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                        .POST(HttpRequest.BodyPublishers.ofByteArray(objectMapper.writeValueAsBytes(body)));
            } else {
                builder.GET();
            }
            HttpResponse<InputStream> response = httpClient.send(
                    builder.build(), HttpResponse.BodyHandlers.ofInputStream());
            byte[] responseBody;
            try (InputStream stream = response.body()) {
                responseBody = stream.readNBytes(properties.getMaxResponseBytes() + 1);
            }
            if (responseBody.length > properties.getMaxResponseBytes()) {
                throw new PaymentProviderException("Toss API response exceeded the configured limit.", true);
            }
            JsonNode json = responseBody.length == 0
                    ? objectMapper.createObjectNode()
                    : objectMapper.readTree(responseBody);
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String code = text(json, "code");
                boolean indeterminate = response.statusCode() >= 500;
                throw new PaymentProviderException(
                        "Toss API rejected the request"
                                + (code == null ? "." : " (" + safeCode(code) + ")."),
                        indeterminate);
            }
            return json;
        } catch (PaymentProviderException exception) {
            throw exception;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new PaymentProviderException("Toss API request was interrupted.", true, exception);
        } catch (IOException | IllegalArgumentException exception) {
            throw new PaymentProviderException("Toss API request failed.", true, exception);
        }
    }

    private String canonicalStatus(String tossStatus) {
        return switch (tossStatus) {
            case "DONE" -> "PAID";
            case "CANCELED", "PARTIAL_CANCELED" -> "CANCELLED";
            case "ABORTED", "EXPIRED" -> "FAILED";
            case "READY", "IN_PROGRESS", "WAITING_FOR_DEPOSIT" -> tossStatus;
            default -> "UNKNOWN";
        };
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || !value.isTextual() ? null : value.textValue();
    }

    private Long longValue(JsonNode node, String field) {
        JsonNode value = node == null ? null : node.get(field);
        return value == null || !value.canConvertToLong() ? null : value.longValue();
    }

    private String safeCode(String code) {
        return code.matches("[A-Z0-9_]{1,80}") ? code : "UNKNOWN";
    }

    private PaymentProviderException contractMismatch() {
        return new PaymentProviderException("Toss API response did not match the stored payment.", true);
    }

    private String cancellationKey(String operation, String providerPaymentId) {
        return UUID.nameUUIDFromBytes(
                (operation + ":" + providerPaymentId).getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static Duration nonNullDuration(Duration value, Duration fallback) {
        return value == null || value.isNegative() || value.isZero() ? fallback : value;
    }
}
