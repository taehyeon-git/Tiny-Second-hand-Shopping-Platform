package com.tinysecondhand.marketplace.product.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.product.dto.ProductDtos;
import com.tinysecondhand.marketplace.product.entity.ProductCondition;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.product.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService products;

    public ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping
    public Page<ProductDtos.ProductSummary> search(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long minPrice,
            @RequestParam(required = false) Long maxPrice,
            @RequestParam(required = false) ProductCondition condition,
            @RequestParam(required = false) SaleStatus saleStatus,
            @RequestParam(required = false) TradeMethod tradeMethod,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) BigDecimal latitude,
            @RequestParam(required = false) BigDecimal longitude,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(defaultValue = "false") boolean includeSold,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return products.search(new ProductDtos.SearchCriteria(
                keyword, categoryId, minPrice, maxPrice, condition, saleStatus, tradeMethod,
                region, latitude, longitude, radiusKm, includeSold, sort, page, size));
    }

    @GetMapping("/{productId}")
    public ProductDtos.ProductDetail detail(
            @PathVariable Long productId, HttpServletRequest request) {
        return products.detail(productId, CurrentUser.idOrNull(), request.getRemoteAddr());
    }

    @PostMapping
    public ResponseEntity<ProductDtos.ProductDetail> create(
            @Valid @RequestBody ProductDtos.ProductRequest request) {
        var created = products.create(CurrentUser.require().id(), request);
        return ResponseEntity.created(URI.create("/api/products/" + created.id())).body(created);
    }

    @PutMapping("/{productId}")
    public ProductDtos.ProductDetail update(
            @PathVariable Long productId,
            @Valid @RequestBody ProductDtos.ProductRequest request) {
        return products.update(productId, CurrentUser.require().id(), request);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long productId) {
        products.delete(productId, CurrentUser.require().id());
    }

    @PatchMapping("/{productId}/status")
    public ProductDtos.ProductDetail status(
            @PathVariable Long productId,
            @Valid @RequestBody ProductDtos.SaleStatusRequest request) {
        return products.changeStatus(productId, CurrentUser.require().id(), request.status());
    }

    @GetMapping("/mine")
    public List<ProductDtos.ProductSummary> mine() {
        return products.mine(CurrentUser.require().id());
    }

    @PostMapping("/{productId}/images")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDtos.ImageResponse upload(
            @PathVariable Long productId,
            @RequestParam MultipartFile file,
            @RequestParam(defaultValue = "false") boolean primary) {
        return products.upload(productId, CurrentUser.require().id(), file, primary);
    }

    @DeleteMapping("/{productId}/images/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteImage(@PathVariable Long productId, @PathVariable Long imageId) {
        products.deleteImage(productId, imageId, CurrentUser.require().id());
    }

    @PutMapping("/{productId}/images/order")
    public List<ProductDtos.ImageResponse> reorderImages(
            @PathVariable Long productId,
            @Valid @RequestBody ProductDtos.ImageOrderRequest request) {
        return products.reorderImages(productId, CurrentUser.require().id(), request);
    }
}
