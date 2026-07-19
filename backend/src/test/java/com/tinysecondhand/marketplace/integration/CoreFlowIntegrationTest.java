package com.tinysecondhand.marketplace.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tinysecondhand.marketplace.admin.dto.AdminDtos;
import com.tinysecondhand.marketplace.admin.service.AdminService;
import com.tinysecondhand.marketplace.auth.service.AuthService;
import com.tinysecondhand.marketplace.auth.service.MockEmailService;
import com.tinysecondhand.marketplace.category.repository.CategoryRepository;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.ProductCondition;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.product.dto.ProductDtos;
import com.tinysecondhand.marketplace.product.service.ProductService;
import com.tinysecondhand.marketplace.delivery.service.DeliveryService;
import com.tinysecondhand.marketplace.payment.service.PaymentService;
import com.tinysecondhand.marketplace.trade.service.TradeService;
import com.tinysecondhand.marketplace.trade.dto.TradeDtos;
import com.tinysecondhand.marketplace.report.repository.ReportAttachmentRepository;
import com.tinysecondhand.marketplace.storage.PrivateStorageProvider;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserRole;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import jakarta.servlet.http.Cookie;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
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
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class CoreFlowIntegrationTest {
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

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired CategoryRepository categories;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired AdminService adminService;
    @Autowired ReportAttachmentRepository reportAttachments;
    @Autowired PrivateStorageProvider privateStorage;
    @Autowired TradeService tradeService;
    @Autowired DeliveryService deliveryService;
    @Autowired PaymentService paymentService;
    @Autowired ProductService productService;
    @Autowired AuthService authService;
    @Autowired MockEmailService mockEmail;

    @Test
    void signupLoginProductCreateSearchAndAccessControl() throws Exception {
        mvc.perform(post("/api/auth/signup")
                        .with(csrf())
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "email", "flow@example.com",
                                "loginId", "flowbuyer",
                                "password", "FlowPassword123!",
                                "nickname", "통합테스트사용자",
                                "region", "서울 마포구"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("flow@example.com"));

        var login = mvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "loginIdOrEmail", "flowbuyer",
                                "password", "FlowPassword123!"))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie session = login.getResponse().getCookie("TINYSESSION");

        var createdProduct = mvc.perform(post("/api/products")
                        .with(csrf())
                        .cookie(session)
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "categoryId", 1,
                                "title", "통합 테스트 카메라",
                                "description", "정상적인 상품 등록 흐름을 검증하기 위한 충분히 긴 설명입니다.",
                                "price", 150000,
                                "condition", "GOOD",
                                "region", "서울 마포구",
                                "tradeMethod", "BOTH",
                                "shippingFeeIncluded", false))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.price").value(150000))
                .andReturn();
        long productId = json.readTree(createdProduct.getResponse().getContentAsByteArray())
                .get("id").asLong();

        mvc.perform(get("/api/products").param("keyword", "카메라"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("통합 테스트 카메라"));

        mvc.perform(get("/api/products").param("keyword", "' OR 1=1 --"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        mvc.perform(post("/api/favorites/{id}", productId).cookie(session))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/products")
                        .with(csrf())
                        .cookie(session)
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "categoryId", 1,
                                "title", "악성 입력",
                                "description", "<script>alert('xss')</script> 충분한 길이의 설명",
                                "price", 1000,
                                "condition", "GOOD",
                                "region", "서울",
                                "tradeMethod", "DIRECT",
                                "shippingFeeIncluded", false))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        MockMultipartFile malicious = new MockMultipartFile(
                "file", "photo.jpg", "image/jpeg", "MZ-not-an-image".getBytes());
        mvc.perform(multipart("/api/products/{id}/images", productId)
                        .file(malicious)
                        .param("primary", "false")
                        .with(csrf())
                        .cookie(session))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_FILE"));

        mvc.perform(get("/api/admin/dashboard").cookie(session))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/auth/signup")
                        .with(csrf())
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "email", "outsider@example.com",
                                "loginId", "outsider",
                                "password", "OutsiderPassword123!",
                                "nickname", "다른사용자",
                                "region", "서울"))))
                .andExpect(status().isCreated());
        var outsiderLogin = mvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "loginIdOrEmail", "outsider",
                                "password", "OutsiderPassword123!"))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie outsiderSession = outsiderLogin.getResponse().getCookie("TINYSESSION");

        mvc.perform(put("/api/products/{id}", productId)
                        .with(csrf())
                        .cookie(outsiderSession)
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "categoryId", 1,
                                "title", "권한 없는 수정",
                                "description", "다른 사용자가 상품을 수정하려는 보안 테스트입니다.",
                                "price", 1000,
                                "condition", "GOOD",
                                "region", "서울",
                                "tradeMethod", "DIRECT",
                                "shippingFeeIncluded", false))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void anonymousCannotCreateProduct() throws Exception {
        mvc.perform(post("/api/products")
                        .with(csrf())
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sanctionRevokesExistingRedisSessionAndBlocksNewLogin() throws Exception {
        User admin = directUser("security-admin@example.com", "securityadmin", "보안관리자", UserRole.ADMIN);
        User target = directUser("suspended@example.com", "suspendeduser", "정지대상", UserRole.USER);
        Cookie session = login("suspendeduser", "StrongPassword123!");

        mvc.perform(get("/api/notifications/unread-count").cookie(session))
                .andExpect(status().isOk());

        adminService.sanction(admin.getId(), target.getId(),
                new AdminDtos.SanctionRequest("SUSPEND", "기존 세션 즉시 폐기 통합 검증"));

        mvc.perform(get("/api/notifications/unread-count").cookie(session))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "loginIdOrEmail", "suspendeduser",
                                "password", "StrongPassword123!"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_SUSPENDED"));
    }

    @Test
    void passwordChangeAndWithdrawalRevokeOtherSessions() throws Exception {
        directUser("password-sessions@example.com", "passwordsessions", "비밀번호세션", UserRole.USER);
        Cookie first = login("passwordsessions", "StrongPassword123!");
        Cookie second = login("passwordsessions", "StrongPassword123!");

        mvc.perform(post("/api/auth/password/change")
                        .with(csrf())
                        .cookie(first)
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "currentPassword", "StrongPassword123!",
                                "newPassword", "ChangedPassword123!"))))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/notifications/unread-count").cookie(second))
                .andExpect(status().isUnauthorized());

        directUser("withdraw-sessions@example.com", "withdrawsessions", "탈퇴세션", UserRole.USER);
        Cookie withdrawFirst = login("withdrawsessions", "StrongPassword123!");
        Cookie withdrawSecond = login("withdrawsessions", "StrongPassword123!");
        mvc.perform(delete("/api/users/me").with(csrf()).cookie(withdrawFirst))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/notifications/unread-count").cookie(withdrawSecond))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reportAttachmentRequiresReporterOrAdministratorAndIsNeverPubliclyCached() throws Exception {
        User seller = directUser("attachment-seller@example.com", "attachmentseller", "첨부판매자", UserRole.USER);
        User reporter = directUser("attachment-reporter@example.com", "attachmentreporter", "첨부신고자", UserRole.USER);
        directUser("attachment-outsider@example.com", "attachmentoutsider", "첨부제삼자", UserRole.USER);
        Product product = products.save(new Product(
                seller,
                categories.findAllByEnabledTrueOrderBySortOrderAsc().getFirst(),
                "비공개 신고 첨부 검증 상품",
                "신고 증거 첨부의 접근 통제를 통합 검증하기 위한 상품 설명입니다.",
                30_000,
                ProductCondition.GOOD,
                "서울",
                null,
                null,
                TradeMethod.DIRECT,
                false));
        Cookie reporterSession = login("attachmentreporter", "StrongPassword123!");
        Cookie outsiderSession = login("attachmentoutsider", "StrongPassword123!");

        var created = mvc.perform(post("/api/reports")
                        .with(csrf())
                        .cookie(reporterSession)
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "targetType", "PRODUCT",
                                "targetId", product.getId(),
                                "reportType", "PROHIBITED_ITEM",
                                "reason", "비공개 신고 첨부 접근 통제를 검증하는 충분한 사유입니다."))))
                .andExpect(status().isCreated())
                .andReturn();
        long reportId = json.readTree(created.getResponse().getContentAsByteArray()).get("id").asLong();

        MockMultipartFile evidence = new MockMultipartFile(
                "file", "evidence.png", "image/png", validPng());
        var attached = mvc.perform(multipart("/api/reports/{id}/attachments", reportId)
                        .file(evidence)
                        .with(csrf())
                        .cookie(reporterSession))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.startsWith(
                        "/api/reports/attachments/")))
                .andReturn();
        long attachmentId = json.readTree(attached.getResponse().getContentAsByteArray()).get("id").asLong();
        String storageKey = reportAttachments.findById(attachmentId).orElseThrow().getStorageKey();

        mvc.perform(get("/api/reports/attachments/{id}", attachmentId))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/reports/attachments/{id}", attachmentId).cookie(outsiderSession))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/reports/attachments/{id}", attachmentId).cookie(reporterSession))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getHeader("Cache-Control"))
                        .isEqualTo("no-store"))
                .andExpect(result -> assertThat(result.getResponse().getHeader("Content-Disposition"))
                        .startsWith("attachment;"));
        mvc.perform(get("/api/files/{key}", storageKey))
                .andExpect(status().isNotFound());

        privateStorage.delete(storageKey);
    }

    @Test
    void shippingAddressIsEditableBeforePaymentAndHiddenFromSellerUntilPaid() {
        User seller = directUser("privacy-seller@example.com", "privacyseller", "배송판매자", UserRole.USER);
        User buyer = directUser("privacy-buyer@example.com", "privacybuyer", "배송구매자", UserRole.USER);
        User outsider = directUser("privacy-outsider@example.com", "privacyoutsider", "배송제삼자", UserRole.USER);
        Product product = products.save(new Product(
                seller,
                categories.findAllByEnabledTrueOrderBySortOrderAsc().getFirst(),
                "배송 개인정보 테스트 상품",
                "결제 전후 배송 개인정보 노출 범위를 검증하기 위한 상품입니다.",
                88_000,
                ProductCondition.GOOD,
                "서울 마포구",
                null,
                null,
                TradeMethod.SHIPPING,
                false));
        TradeDtos.TradeResponse requested = tradeService.request(
                buyer.getId(), product.getId(), TradeMethod.SHIPPING);
        tradeService.accept(requested.id(), seller.getId());

        deliveryService.registerAddress(requested.id(), buyer.getId(),
                new TradeDtos.DeliveryAddressRequest(
                        "첫 수령인", "010-1111-2222", "04001", "서울 마포구 첫 주소", "101호"));
        deliveryService.registerAddress(requested.id(), buyer.getId(),
                new TradeDtos.DeliveryAddressRequest(
                        "수정 수령인", "010-3333-4444", "04002", "서울 마포구 수정 주소", "202호"));

        assertThat(deliveryService.detail(requested.id(), buyer.getId()).address())
                .isEqualTo("서울 마포구 수정 주소");
        assertThat(deliveryService.detail(requested.id(), seller.getId()).address()).isNull();
        assertThatThrownBy(() -> deliveryService.detail(requested.id(), outsider.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.ACCESS_DENIED);

        assertThatThrownBy(() -> productService.update(
                product.getId(), seller.getId(), new ProductDtos.ProductRequest(
                        product.getCategory().getId(), "변경 시도 상품", "활성 거래 중 변경을 차단해야 하는 설명입니다.",
                        90_000, ProductCondition.GOOD, "서울", null, null, TradeMethod.SHIPPING, false)))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_STATE);

        paymentService.pay(
                requested.id(), buyer.getId(), "privacy-payment-key-0001", 88_000L);
        TradeDtos.DeliveryResponse sellerView = deliveryService.detail(requested.id(), seller.getId());
        assertThat(sellerView.address()).isEqualTo("서울 마포구 수정 주소");
        assertThat(sellerView.maskedPhone()).contains("****");
    }

    @Test
    void newPasswordResetTokenInvalidatesPreviousTokenAndExistingSession() throws Exception {
        directUser("reset-security@example.com", "resetsecurity", "재설정보안", UserRole.USER);
        Cookie existingSession = login("resetsecurity", "StrongPassword123!");

        authService.requestPasswordReset("reset-security@example.com");
        String first = mockEmail.latest("reset-security@example.com").resetToken();
        authService.requestPasswordReset("reset-security@example.com");
        String second = mockEmail.latest("reset-security@example.com").resetToken();

        assertThatThrownBy(() -> authService.confirmPasswordReset(first, "ResetPassword123!"))
                .isInstanceOf(BusinessException.class)
                .extracting(error -> ((BusinessException) error).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_REQUEST);
        authService.confirmPasswordReset(second, "ResetPassword123!");
        mvc.perform(get("/api/notifications/unread-count").cookie(existingSession))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownAuthenticatedPathReturns404WithRequestId() throws Exception {
        directUser("not-found@example.com", "notfounduser", "없는경로", UserRole.USER);
        Cookie session = login("notfounduser", "StrongPassword123!");
        mvc.perform(get("/api/route-that-does-not-exist").cookie(session))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.requestId").isNotEmpty())
                .andExpect(result -> assertThat(result.getResponse().getHeader("X-Request-Id")).isNotBlank());
    }

    private Cookie login(String loginId, String password) throws Exception {
        var result = mvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of(
                                "loginIdOrEmail", loginId,
                                "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getCookie("TINYSESSION");
    }

    private User directUser(String email, String loginId, String nickname, UserRole role) {
        return users.save(new User(
                email, loginId, passwordEncoder.encode("StrongPassword123!"), nickname, role));
    }

    private byte[] validPng() throws Exception {
        BufferedImage image = new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
