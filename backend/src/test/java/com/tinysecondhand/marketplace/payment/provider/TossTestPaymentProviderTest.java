package com.tinysecondhand.marketplace.payment.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tinysecondhand.marketplace.payment.config.TossPaymentProperties;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TossTestPaymentProviderTest {
    private static final String SECRET_KEY = "test_sk_stub-secret";
    private static final String PAYMENT_KEY = "payment_stub_123";
    private static final String ORDER_ID = "TINY-order_stub_123";
    private static final long AMOUNT = 50_000L;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpServer server;
    private TossPaymentProperties properties;
    private TossTestPaymentProvider provider;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        properties = new TossPaymentProperties();
        properties.setClientKey("test_ck_stub-client");
        properties.setSecretKey(SECRET_KEY);
        properties.setApiBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        properties.setConnectTimeout(Duration.ofSeconds(1));
        properties.setRequestTimeout(Duration.ofSeconds(2));
        provider = new TossTestPaymentProvider(properties, objectMapper);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void confirmsWithOfficialBodyBasicAuthenticationAndIdempotencyKey() {
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> idempotency = new AtomicReference<>();
        AtomicReference<JsonNode> request = new AtomicReference<>();
        server.createContext("/v1/payments/confirm", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            idempotency.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
            request.set(objectMapper.readTree(exchange.getRequestBody()));
            respond(exchange, 200, paymentJson(PAYMENT_KEY, ORDER_ID, "DONE", AMOUNT));
        });

        PaymentProvider.PaymentResult result = provider.confirmPayment(
                PAYMENT_KEY, ORDER_ID, AMOUNT, "confirm-idempotency-1234");

        assertThat(result.success()).isTrue();
        assertThat(result.status()).isEqualTo("PAID");
        assertThat(result.providerOrderId()).isEqualTo(ORDER_ID);
        assertThat(result.totalAmount()).isEqualTo(AMOUNT);
        assertThat(authorization.get()).isEqualTo("Basic " + Base64.getEncoder().encodeToString(
                (SECRET_KEY + ":").getBytes(StandardCharsets.UTF_8)));
        assertThat(idempotency.get()).isEqualTo("confirm-idempotency-1234");
        assertThat(request.get().fieldNames()).toIterable()
                .containsExactlyInAnyOrder("paymentKey", "orderId", "amount");
        assertThat(request.get().get("amount").longValue()).isEqualTo(AMOUNT);
    }

    @Test
    void rejectsMismatchedOrderOrAmountFromProviderResponse() {
        server.createContext("/v1/payments/confirm", exchange -> respond(
                exchange, 200, paymentJson(PAYMENT_KEY, "TINY-other_order", "DONE", AMOUNT + 1)));

        assertThatThrownBy(() -> provider.confirmPayment(
                PAYMENT_KEY, ORDER_ID, AMOUNT, "confirm-idempotency-1234"))
                .isInstanceOf(PaymentProviderException.class)
                .extracting(error -> ((PaymentProviderException) error).isIndeterminate())
                .isEqualTo(true);
    }

    @Test
    void mapsInvalidApiAuthenticationWithoutExposingProviderMessage() {
        server.createContext("/v1/payments/confirm", exchange -> respond(
                exchange,
                401,
                "{\"code\":\"UNAUTHORIZED_KEY\",\"message\":\"secret provider detail\"}"));

        assertThatThrownBy(() -> provider.confirmPayment(
                PAYMENT_KEY, ORDER_ID, AMOUNT, "confirm-idempotency-1234"))
                .isInstanceOf(PaymentProviderException.class)
                .satisfies(error -> {
                    PaymentProviderException exception = (PaymentProviderException) error;
                    assertThat(exception.isIndeterminate()).isFalse();
                    assertThat(exception.getMessage()).contains("UNAUTHORIZED_KEY");
                    assertThat(exception.getMessage()).doesNotContain("secret provider detail");
                });
    }

    @Test
    void timesOutWithoutUnboundedRetry() {
        properties.setRequestTimeout(Duration.ofMillis(100));
        provider = new TossTestPaymentProvider(properties, objectMapper);
        server.createContext("/v1/payments/confirm", exchange -> {
            try {
                Thread.sleep(500);
                respond(exchange, 200, paymentJson(PAYMENT_KEY, ORDER_ID, "DONE", AMOUNT));
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        });
        server.createContext("/v1/payments/" + PAYMENT_KEY, exchange -> respond(
                exchange, 503, "{\"code\":\"PROVIDER_DELAY\"}"));

        assertThatThrownBy(() -> provider.confirmPayment(
                PAYMENT_KEY, ORDER_ID, AMOUNT, "confirm-idempotency-1234"))
                .isInstanceOf(PaymentProviderException.class)
                .extracting(error -> ((PaymentProviderException) error).isIndeterminate())
                .isEqualTo(true);
    }

    @Test
    void retrievesAndFullyCancelsPayment() {
        AtomicReference<JsonNode> cancelRequest = new AtomicReference<>();
        AtomicReference<String> cancelIdempotency = new AtomicReference<>();
        server.createContext("/v1/payments/" + PAYMENT_KEY, exchange -> {
            if (exchange.getRequestURI().getPath().endsWith("/cancel")) {
                cancelRequest.set(objectMapper.readTree(exchange.getRequestBody()));
                cancelIdempotency.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
                respond(exchange, 200, paymentJson(PAYMENT_KEY, ORDER_ID, "CANCELED", AMOUNT));
            } else {
                respond(exchange, 200, paymentJson(PAYMENT_KEY, ORDER_ID, "DONE", AMOUNT));
            }
        });

        PaymentProvider.PaymentResult queried = provider.getPaymentStatus(PAYMENT_KEY);
        PaymentProvider.PaymentResult refunded = provider.refundPayment(
                PAYMENT_KEY, AMOUNT, "구매자와 합의한 전액 환불");

        assertThat(queried.status()).isEqualTo("PAID");
        assertThat(refunded.status()).isEqualTo("REFUNDED");
        assertThat(cancelRequest.get().fieldNames()).toIterable().containsExactly("cancelReason");
        assertThat(cancelRequest.get().has("cancelAmount")).isFalse();
        assertThat(cancelIdempotency.get()).isEqualTo(UUID.nameUUIDFromBytes(
                ("refund:" + PAYMENT_KEY).getBytes(StandardCharsets.UTF_8)).toString());
    }

    private String paymentJson(String paymentKey, String orderId, String status, long amount) {
        return """
                {"paymentKey":"%s","orderId":"%s","status":"%s","totalAmount":%d}
                """.formatted(paymentKey, orderId, status, amount);
    }

    private void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
