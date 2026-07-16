package com.tinysecondhand.marketplace.recommendation.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.product.dto.ProductDtos;
import com.tinysecondhand.marketplace.product.entity.ProductCondition;
import com.tinysecondhand.marketplace.recommendation.service.RecommendationService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {
    private final RecommendationService recommendations;

    public RecommendationController(RecommendationService recommendations) {
        this.recommendations = recommendations;
    }

    @GetMapping
    public List<ProductDtos.ProductSummary> recommend() {
        return recommendations.recommend(CurrentUser.require().id());
    }

    @GetMapping("/price")
    public RecommendationService.PriceRecommendation price(
            @RequestParam Long categoryId,
            @RequestParam ProductCondition condition) {
        return recommendations.price(categoryId, condition);
    }

    @GetMapping("/recent")
    public List<ProductDtos.ProductSummary> recent() {
        return recommendations.recent(CurrentUser.require().id());
    }
}
