package com.tinysecondhand.marketplace.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.tinysecondhand.marketplace.category.repository.CategoryRepository;
import com.tinysecondhand.marketplace.delivery.service.DeliveryService;
import com.tinysecondhand.marketplace.payment.dto.PaymentDtos;
import com.tinysecondhand.marketplace.payment.service.PaymentService;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.ProductCondition;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.repository.TradeTransactionRepository;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@SpringBootTest(properties = {
        "app.seed.enabled=false",
        "app.storage.provider=local",
        "app.rate-limit.enabled=false",
        "app.payment.provider=toss-test",
        "app.payment.toss.client-key=test_ck_http-stub",
        "app.payment.toss.secret-key=test_sk_http-stub",
        "app.payment.toss.allow-test-stub-endpoint=true",
        "app.public-url=http://localhost",
        "spring.session.store-type=redis"
})
@Testcontainers(disabledWithoutDocker = true)
class TossPaymentFlowIntegrationTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final AtomicInteger CONFIRM_REQUESTS = new AtomicInteger();
    private static final HttpServer TOSS_STUB = startTossStub();

    @Container
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.9-alpine");

    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7.4.2-alpine"))
                    .withExposedPorts(6379);

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> "");
        registry.add("app.payment.toss.api-base-url", () ->
                "http://127.0.0.1:" + TOSS_STUB.getAddress().getPort());
    }

    @Autowired UserRepository users;
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired TradeTransactionRepository transactionRepository;
    @Autowired TradeService trades;
    @Autowired PaymentService payments;
    @Autowired DeliveryService deliveries;
    @Autowired PasswordEncoder passwordEncoder;

    @AfterAll
    static void stopStub() {
        TOSS_STUB.stop(0);
    }

    @Test
    void completesStubbedTossPaymentAndContinuesExistingShippingFlow() {
        User seller = user("toss-seller@example.com", "tossseller", "토스판매자");
        User buyer = user("toss-buyer@example.com", "tossbuyer", "토스구매자");
        Product product = products.save(new Product(
                seller,
                categories.findAllByEnabledTrueOrderBySortOrderAsc().getFirst(),
                "토스 HTTP Stub 통합 상품",
                "실제 토스 API를 호출하지 않는 자동 통합 테스트 상품입니다.",
                88_000,
                ProductCondition.GOOD,
                "서울",
                null,
                null,
                TradeMethod.SHIPPING,
                true));
        TradeDtos.TradeResponse requested = trades.request(
                buyer.getId(), product.getId(), TradeMethod.SHIPPING);
        trades.accept(requested.id(), seller.getId());
        deliveries.registerAddress(
                requested.id(),
                buyer.getId(),
                new TradeDtos.DeliveryAddressRequest(
                        "토스 구매자", "010-1234-5678", "04001", "서울 테스트로 1", "101호"));

        PaymentDtos.TossPrepareResponse prepared = payments.prepareToss(requested.id(), buyer.getId());
        String paymentKey = "payment_stub_" + prepared.paymentId();
        TradeDtos.PaymentResponse paid = payments.confirmToss(
                buyer.getId(), paymentKey, prepared.orderId(), prepared.amount());
        TradeDtos.PaymentResponse repeated = payments.confirmToss(
                buyer.getId(), paymentKey, prepared.orderId(), prepared.amount());

        assertThat(paid.status()).isEqualTo("PAID");
        assertThat(repeated.id()).isEqualTo(paid.id());
        assertThat(CONFIRM_REQUESTS).hasValue(1);
        assertThat(transactionRepository.findById(requested.id()).orElseThrow().getStatus())
                .isEqualTo(TradeStatus.PAID);

        deliveries.ship(
                requested.id(),
                seller.getId(),
                new TradeDtos.ShippingRequest("우체국택배", "TOSS-STUB-123456"));
        assertThat(transactionRepository.findById(requested.id()).orElseThrow().getStatus())
                .isEqualTo(TradeStatus.SHIPPED);
    }

    private User user(String email, String loginId, String nickname) {
        return users.save(new User(
                email,
                loginId,
                passwordEncoder.encode("StrongPassword123!"),
                nickname,
                UserRole.USER));
    }

    private static HttpServer startTossStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/v1/payments/confirm", exchange -> {
                CONFIRM_REQUESTS.incrementAndGet();
                JsonNode request = JSON.readTree(exchange.getRequestBody());
                String response = """
                        {"paymentKey":"%s","orderId":"%s","status":"DONE","totalAmount":%d}
                        """.formatted(
                        request.get("paymentKey").textValue(),
                        request.get("orderId").textValue(),
                        request.get("amount").longValue());
                respond(exchange, 200, response);
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
