package com.tinysecondhand.marketplace.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.tinysecondhand.marketplace.category.repository.CategoryRepository;
import com.tinysecondhand.marketplace.delivery.service.DeliveryService;
import com.tinysecondhand.marketplace.payment.service.PaymentService;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.ProductCondition;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.repository.TradeTransactionRepository;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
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
        "spring.session.store-type=redis"
})
@Testcontainers(disabledWithoutDocker = true)
class ConcurrencyIntegrationTest {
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
    }

    @Autowired UserRepository users;
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired TradeTransactionRepository transactions;
    @Autowired TradeService trades;
    @Autowired PaymentService payments;
    @Autowired DeliveryService deliveryService;
    @Autowired PasswordEncoder passwordEncoder;

    @Test
    void onlyOneConcurrentPurchaseRequestCanBeAcceptedAndPaymentIsIdempotent() throws Exception {
        User seller = user("con-seller@example.com", "conseller", "동시성판매자");
        User buyerOne = user("con-buyer1@example.com", "conbuyer1", "첫번째구매자");
        User buyerTwo = user("con-buyer2@example.com", "conbuyer2", "두번째구매자");
        Product product = products.save(new Product(
                seller,
                categories.findAllByEnabledTrueOrderBySortOrderAsc().getFirst(),
                "동시 수락 테스트 상품",
                "동시에 들어온 두 요청 중 하나만 수락되어야 하는 상품입니다.",
                210_000,
                ProductCondition.GOOD,
                "서울",
                null,
                null,
                TradeMethod.SHIPPING,
                true));

        TradeDtos.TradeResponse first = trades.request(buyerOne.getId(), product.getId(), TradeMethod.SHIPPING);
        TradeDtos.TradeResponse second = trades.request(buyerTwo.getId(), product.getId(), TradeMethod.SHIPPING);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger accepted = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(2)) {
            List<java.util.concurrent.Future<?>> futures = List.of(
                    executor.submit(() -> attemptAccept(first.id(), seller.getId(), ready, start, accepted)),
                    executor.submit(() -> attemptAccept(second.id(), seller.getId(), ready, start, accepted)));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            for (var future : futures) {
                future.get(10, TimeUnit.SECONDS);
            }
        }

        assertThat(accepted).hasValue(1);
        assertThat(transactions.findAllByProductIdAndStatus(product.getId(), TradeStatus.PAYMENT_PENDING))
                .hasSize(1);
        assertThat(transactions.findAllByProductIdAndStatus(product.getId(), TradeStatus.REJECTED))
                .hasSize(1);
        assertThat(products.findById(product.getId()).orElseThrow().getSaleStatus())
                .isEqualTo(SaleStatus.RESERVED);

        var payable = transactions.findAllByProductIdAndStatus(product.getId(), TradeStatus.PAYMENT_PENDING).getFirst();
        deliveryService.registerAddress(
                payable.getId(),
                payable.getBuyer().getId(),
                new TradeDtos.DeliveryAddressRequest(
                        "동시성 구매자",
                        "010-1234-5678",
                        "04001",
                        "서울 마포구 테스트로 1",
                        "101호"));
        String idempotencyKey = "payment-idempotency-test-0001";
        CountDownLatch paymentReady = new CountDownLatch(2);
        CountDownLatch paymentStart = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstPayment = executor.submit(() -> pay(
                    payable.getId(), payable.getBuyer().getId(), payable.getAgreedPrice(),
                    idempotencyKey, paymentReady, paymentStart));
            var secondPayment = executor.submit(() -> pay(
                    payable.getId(), payable.getBuyer().getId(), payable.getAgreedPrice(),
                    idempotencyKey, paymentReady, paymentStart));
            assertThat(paymentReady.await(5, TimeUnit.SECONDS)).isTrue();
            paymentStart.countDown();
            TradeDtos.PaymentResponse paid = firstPayment.get(10, TimeUnit.SECONDS);
            TradeDtos.PaymentResponse repeated = secondPayment.get(10, TimeUnit.SECONDS);
            assertThat(repeated.id()).isEqualTo(paid.id());
            assertThat(repeated.status()).isEqualTo("PAID");
        }
    }

    private void attemptAccept(
            Long transactionId,
            Long sellerId,
            CountDownLatch ready,
            CountDownLatch start,
            AtomicInteger accepted) {
        ready.countDown();
        try {
            start.await(5, TimeUnit.SECONDS);
            trades.accept(transactionId, sellerId);
            accepted.incrementAndGet();
        } catch (Exception expectedConflict) {
            // 한 요청은 상품 잠금과 상태 검증에 의해 실패해야 합니다.
        }
    }

    private TradeDtos.PaymentResponse pay(
            Long transactionId,
            Long buyerId,
            long amount,
            String idempotencyKey,
            CountDownLatch ready,
            CountDownLatch start) throws Exception {
        ready.countDown();
        start.await(5, TimeUnit.SECONDS);
        return payments.pay(transactionId, buyerId, idempotencyKey, amount);
    }

    private User user(String email, String loginId, String nickname) {
        User user = users.save(new User(
                email, loginId, passwordEncoder.encode("StrongPassword123!"), nickname, UserRole.USER));
        return user;
    }
}
