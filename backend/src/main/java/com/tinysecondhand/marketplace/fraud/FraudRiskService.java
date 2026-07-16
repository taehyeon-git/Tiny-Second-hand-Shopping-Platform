package com.tinysecondhand.marketplace.fraud;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class FraudRiskService {
    public Result calculate(Signals signals) {
        int score = 0;
        List<String> reasons = new ArrayList<>();
        if (signals.productsLastHour() >= 8) {
            score += 25;
            reasons.add("짧은 시간 내 대량 상품 등록");
        }
        if (signals.priceRatioToCategoryMedian() > 0
                && signals.priceRatioToCategoryMedian() < 0.35) {
            score += 25;
            reasons.add("카테고리 시세보다 지나치게 낮은 가격");
        }
        if (signals.duplicateDescriptionCount() >= 3) {
            score += 15;
            reasons.add("동일한 설명 반복");
        }
        if (signals.reportCount() >= 3) {
            score += 15;
            reasons.add("신고 누적");
        }
        if (signals.newAccountHighValueTrade()) {
            score += 15;
            reasons.add("신규 계정의 고액 거래");
        }
        if (signals.paymentFailureCount() >= 3) {
            score += 10;
            reasons.add("결제 실패 반복");
        }
        if (signals.externalMessengerPhrase()) {
            score += 20;
            reasons.add("외부 메신저 유도");
        }
        if (signals.prohibitedKeyword()) {
            score += 40;
            reasons.add("판매 제한 키워드");
        }
        return new Result(Math.min(100, score), reasons, score >= 60);
    }

    public record Signals(
            int productsLastHour,
            double priceRatioToCategoryMedian,
            int duplicateDescriptionCount,
            int reportCount,
            boolean newAccountHighValueTrade,
            int paymentFailureCount,
            boolean externalMessengerPhrase,
            boolean prohibitedKeyword) {}

    public record Result(int score, List<String> reasons, boolean needsReview) {}
}
