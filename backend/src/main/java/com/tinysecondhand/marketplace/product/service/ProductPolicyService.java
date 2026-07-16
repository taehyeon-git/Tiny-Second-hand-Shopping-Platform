package com.tinysecondhand.marketplace.product.service;

import com.tinysecondhand.marketplace.admin.repository.ProhibitedKeywordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;

@Service
public class ProductPolicyService {
    private final ProhibitedKeywordRepository keywords;

    public ProductPolicyService(ProhibitedKeywordRepository keywords) {
        this.keywords = keywords;
    }

    @Transactional(readOnly = true)
    public Inspection inspect(String title, String description) {
        String text = (title + " " + description).toLowerCase();
        if (text.contains("<script")
                || text.contains("javascript:")
                || text.contains("onerror=")
                || text.contains("onload=")) {
            throw new BusinessException(
                    ErrorCode.INVALID_REQUEST,
                    "허용되지 않은 스크립트 형태의 내용이 포함되어 있습니다.");
        }
        var matched = keywords.findAllByEnabledTrue().stream()
                .filter(keyword -> text.contains(keyword.getKeyword().toLowerCase()))
                .toList();
        int score = matched.stream().mapToInt(keyword -> keyword.getSeverity()).max().orElse(0);
        String reason = matched.isEmpty()
                ? null
                : "판매 제한 키워드 감지: " + matched.stream()
                        .map(keyword -> keyword.getKeyword())
                        .limit(3)
                        .reduce((a, b) -> a + ", " + b)
                        .orElse("");
        return new Inspection(score, reason);
    }

    public record Inspection(int riskScore, String reason) {
        public boolean requiresHold() {
            return riskScore >= 80;
        }
    }
}
