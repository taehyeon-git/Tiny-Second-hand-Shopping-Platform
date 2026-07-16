package com.tinysecondhand.marketplace.favorite.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.product.dto.ProductDtos;
import com.tinysecondhand.marketplace.product.service.ProductService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/favorites")
public class FavoriteController {
    private final ProductService products;

    public FavoriteController(ProductService products) {
        this.products = products;
    }

    @GetMapping
    public Page<ProductDtos.ProductSummary> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return products.favorites(CurrentUser.require().id(), page, size);
    }

    @PostMapping("/{productId}")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDtos.FavoriteResponse favorite(@PathVariable Long productId) {
        return products.favorite(CurrentUser.require().id(), productId);
    }

    @DeleteMapping("/{productId}")
    public ProductDtos.FavoriteResponse unfavorite(@PathVariable Long productId) {
        return products.unfavorite(CurrentUser.require().id(), productId);
    }
}
