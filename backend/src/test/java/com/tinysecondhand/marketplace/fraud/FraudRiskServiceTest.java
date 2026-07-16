package com.tinysecondhand.marketplace.fraud;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FraudRiskServiceTest {
    private final FraudRiskService service = new FraudRiskService();

    @Test
    void producesExplainableReviewScoreWithoutAutomaticSanction() {
        FraudRiskService.Result result = service.calculate(new FraudRiskService.Signals(
                9, 0.25, 4, 3, true, 4, true, false));

        assertThat(result.score()).isEqualTo(100);
        assertThat(result.needsReview()).isTrue();
        assertThat(result.reasons()).contains(
                "짧은 시간 내 대량 상품 등록",
                "카테고리 시세보다 지나치게 낮은 가격",
                "외부 메신저 유도");
    }

    @Test
    void ordinaryActivityHasNoRisk() {
        FraudRiskService.Result result = service.calculate(new FraudRiskService.Signals(
                1, 0.9, 0, 0, false, 0, false, false));
        assertThat(result.score()).isZero();
        assertThat(result.needsReview()).isFalse();
    }
}
