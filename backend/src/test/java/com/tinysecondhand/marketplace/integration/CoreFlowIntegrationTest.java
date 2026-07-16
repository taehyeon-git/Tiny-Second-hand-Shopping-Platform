package com.tinysecondhand.marketplace.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import jakarta.servlet.http.Cookie;
import org.springframework.mock.web.MockMultipartFile;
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
}
