package com.tinysecondhand.marketplace.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tinysecondhand.marketplace.category.entity.Category;
import com.tinysecondhand.marketplace.category.repository.CategoryRepository;
import com.tinysecondhand.marketplace.favorite.repository.FavoriteRepository;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.product.dto.ProductDtos;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.ProductCondition;
import com.tinysecondhand.marketplace.product.entity.ProductImage;
import com.tinysecondhand.marketplace.product.entity.TradeMethod;
import com.tinysecondhand.marketplace.product.repository.ProductImageRepository;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.product.repository.ProductViewRepository;
import com.tinysecondhand.marketplace.storage.ImageUploadService;
import com.tinysecondhand.marketplace.trade.repository.TradeTransactionRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock ProductRepository products;
    @Mock ProductImageRepository images;
    @Mock ProductViewRepository views;
    @Mock CategoryRepository categories;
    @Mock UserRepository users;
    @Mock FavoriteRepository favorites;
    @Mock ImageUploadService uploads;
    @Mock ProductPolicyService policy;
    @Mock NotificationService notifications;
    @Mock TradeTransactionRepository transactions;

    private ProductService service;

    @BeforeEach
    void setUp() {
        service = new ProductService(
                products,
                images,
                views,
                categories,
                users,
                favorites,
                uploads,
                policy,
                notifications,
                transactions,
                8);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchLoadsAllThumbnailsWithOneBatchQueryAndKeepsPagination() {
        Product first = product(1L, "대표 이미지 상품");
        Product second = product(2L, "이미지 없는 상품");
        ProductImage firstImage = new ProductImage(
                first,
                "products/first.jpg",
                "first.jpg",
                "image/jpeg",
                100,
                "/api/files/products/first.jpg",
                "/api/files/products/first-thumb.jpg",
                0,
                true);
        PageRequest pageable = PageRequest.of(1, 2);
        when(products.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(first, second), pageable, 6));
        when(images.findAllByProductIdInOrderByProductIdAscSortOrderAsc(List.of(1L, 2L)))
                .thenReturn(List.of(firstImage));

        var result = service.search(criteria(1, 2));

        assertThat(result.getNumber()).isEqualTo(1);
        assertThat(result.getSize()).isEqualTo(2);
        assertThat(result.getTotalElements()).isEqualTo(6);
        assertThat(result.getContent())
                .extracting(ProductDtos.ProductSummary::thumbnailUrl)
                .containsExactly("/api/files/products/first-thumb.jpg", null);
        verify(images).findAllByProductIdInOrderByProductIdAscSortOrderAsc(List.of(1L, 2L));
        verify(images, never()).findAllByProductIdOrderBySortOrderAsc(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void emptySearchDoesNotIssueAnImageQuery() {
        when(products.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        var result = service.search(criteria(0, 20));

        assertThat(result).isEmpty();
        verify(images, never()).findAllByProductIdInOrderByProductIdAscSortOrderAsc(any());
    }

    private Product product(Long id, String title) {
        Product product = new Product(
                mock(User.class),
                mock(Category.class),
                title,
                title + " 설명",
                10_000,
                ProductCondition.GOOD,
                "서울 마포구",
                null,
                null,
                TradeMethod.SHIPPING,
                false);
        ReflectionTestUtils.setField(product, "id", id);
        ReflectionTestUtils.setField(product, "createdAt", Instant.parse("2026-01-01T00:00:00Z"));
        return product;
    }

    private ProductDtos.SearchCriteria criteria(int page, int size) {
        return new ProductDtos.SearchCriteria(
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                "latest",
                page,
                size);
    }
}
