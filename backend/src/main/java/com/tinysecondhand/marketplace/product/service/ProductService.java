package com.tinysecondhand.marketplace.product.service;

import com.tinysecondhand.marketplace.category.entity.Category;
import com.tinysecondhand.marketplace.category.repository.CategoryRepository;
import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.favorite.entity.Favorite;
import com.tinysecondhand.marketplace.favorite.repository.FavoriteRepository;
import com.tinysecondhand.marketplace.product.dto.ProductDtos;
import com.tinysecondhand.marketplace.product.entity.Product;
import com.tinysecondhand.marketplace.product.entity.ProductImage;
import com.tinysecondhand.marketplace.product.entity.ProductView;
import com.tinysecondhand.marketplace.product.entity.SaleStatus;
import com.tinysecondhand.marketplace.product.repository.ProductImageRepository;
import com.tinysecondhand.marketplace.product.repository.ProductRepository;
import com.tinysecondhand.marketplace.product.repository.ProductViewRepository;
import com.tinysecondhand.marketplace.storage.ImageUploadService;
import com.tinysecondhand.marketplace.notification.service.NotificationService;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.repository.TradeTransactionRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.LinkedHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductService {
    private static final Set<String> SORTS = Set.of("latest", "priceAsc", "priceDesc", "views", "favorites");
    private final ProductRepository products;
    private final ProductImageRepository images;
    private final ProductViewRepository views;
    private final CategoryRepository categories;
    private final UserRepository users;
    private final FavoriteRepository favorites;
    private final ImageUploadService uploads;
    private final ProductPolicyService policy;
    private final int maxImages;
    private final NotificationService notifications;
    private final TradeTransactionRepository transactions;
    private static final Set<TradeStatus> PROTECTED_TRADE_STATUSES = Set.of(
            TradeStatus.PAYMENT_PENDING,
            TradeStatus.PAID,
            TradeStatus.PREPARING_SHIPMENT,
            TradeStatus.SHIPPED,
            TradeStatus.DIRECT_MEETING_PENDING,
            TradeStatus.DELIVERED,
            TradeStatus.PURCHASE_CONFIRMED,
            TradeStatus.CANCEL_REQUESTED,
            TradeStatus.REFUND_REQUESTED,
            TradeStatus.DISPUTED);

    public ProductService(
            ProductRepository products,
            ProductImageRepository images,
            ProductViewRepository views,
            CategoryRepository categories,
            UserRepository users,
            FavoriteRepository favorites,
            ImageUploadService uploads,
            ProductPolicyService policy,
            NotificationService notifications,
            TradeTransactionRepository transactions,
            @Value("${app.storage.max-images-per-product:8}") int maxImages) {
        this.products = products;
        this.images = images;
        this.views = views;
        this.categories = categories;
        this.users = users;
        this.favorites = favorites;
        this.uploads = uploads;
        this.policy = policy;
        this.notifications = notifications;
        this.transactions = transactions;
        this.maxImages = maxImages;
    }

    @Transactional
    public ProductDtos.ProductDetail create(Long sellerId, ProductDtos.ProductRequest request) {
        ProductPolicyService.Inspection inspection = policy.inspect(request.title(), request.description());
        Product product = new Product(
                requireUser(sellerId),
                requireCategory(request.categoryId()),
                request.title(),
                request.description(),
                request.price(),
                request.condition(),
                request.region(),
                request.latitude(),
                request.longitude(),
                request.tradeMethod(),
                request.shippingFeeIncluded());
        if (inspection.requiresHold()) {
            product.hide(inspection.reason());
        }
        products.save(product);
        return map(product, sellerId);
    }

    @Transactional
    public ProductDtos.ProductDetail update(
            Long productId, Long actorId, ProductDtos.ProductRequest request) {
        Product product = requireOwned(productId, actorId);
        ensureNoProtectedTransaction(product);
        long previousPrice = product.getPrice();
        SaleStatus previousStatus = product.getSaleStatus();
        ProductPolicyService.Inspection inspection = policy.inspect(request.title(), request.description());
        product.update(
                requireCategory(request.categoryId()),
                request.title(),
                request.description(),
                request.price(),
                request.condition(),
                request.region(),
                request.latitude(),
                request.longitude(),
                request.tradeMethod(),
                request.shippingFeeIncluded());
        if (inspection.requiresHold()) {
            product.hide(inspection.reason());
        }
        notifyFavoriteChanges(product, previousPrice, previousStatus);
        return map(product, actorId);
    }

    @Transactional
    public void delete(Long productId, Long actorId) {
        Product product = requireOwned(productId, actorId);
        ensureNoProtectedTransaction(product);
        List<ProductImage> productImages = images.findAllByProductIdOrderBySortOrderAsc(productId);
        images.deleteAll(productImages);
        images.flush();
        product.changeSaleStatus(SaleStatus.DELETED);
        productImages.forEach(image -> deleteAfterCommit(
                image.getStorageKey(), thumbnailKey(image)));
    }

    @Transactional
    public ProductDtos.ProductDetail changeStatus(
            Long productId, Long actorId, SaleStatus target) {
        Product product = requireOwned(productId, actorId);
        ensureNoProtectedTransaction(product);
        long previousPrice = product.getPrice();
        SaleStatus previousStatus = product.getSaleStatus();
        product.changeSaleStatus(target);
        notifyFavoriteChanges(product, previousPrice, previousStatus);
        return map(product, actorId);
    }

    @Transactional
    public ProductDtos.ProductDetail detail(Long productId, Long viewerId, String viewerKey) {
        Product product = products.findById(productId)
                .filter(item -> item.getSaleStatus() != SaleStatus.DELETED)
                .filter(item -> item.getSaleStatus() != SaleStatus.HIDDEN
                        || (viewerId != null && item.getSeller().getId().equals(viewerId)))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        products.incrementViewCount(productId);
        views.save(new ProductView(
                product,
                viewerId == null ? null : requireUser(viewerId),
                Integer.toHexString((viewerKey == null ? "" : viewerKey).hashCode())));
        return map(product, viewerId);
    }

    @Transactional(readOnly = true)
    public Page<ProductDtos.ProductSummary> search(ProductDtos.SearchCriteria criteria) {
        int size = Math.max(1, Math.min(criteria.size(), 50));
        int page = Math.max(0, criteria.page());
        String sortKey = SORTS.contains(criteria.sort()) ? criteria.sort() : "latest";
        Sort sort = switch (sortKey) {
            case "priceAsc" -> Sort.by(Sort.Direction.ASC, "price");
            case "priceDesc" -> Sort.by(Sort.Direction.DESC, "price");
            case "views" -> Sort.by(Sort.Direction.DESC, "viewCount");
            case "favorites" -> Sort.by(Sort.Direction.DESC, "favoriteCount");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
        Specification<Product> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(root.get("saleStatus").in(
                    Boolean.TRUE.equals(criteria.includeSold())
                            ? List.of(SaleStatus.ON_SALE, SaleStatus.RESERVED, SaleStatus.SOLD)
                            : List.of(SaleStatus.ON_SALE, SaleStatus.RESERVED)));
            if (criteria.keyword() != null && !criteria.keyword().isBlank()) {
                String value = "%" + criteria.keyword().trim().toLowerCase() + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("title")), value),
                        builder.like(builder.lower(root.get("description")), value)));
            }
            if (criteria.categoryId() != null) {
                predicates.add(builder.equal(root.get("category").get("id"), criteria.categoryId()));
            }
            if (criteria.minPrice() != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.get("price"), criteria.minPrice()));
            }
            if (criteria.maxPrice() != null) {
                predicates.add(builder.lessThanOrEqualTo(root.get("price"), criteria.maxPrice()));
            }
            if (criteria.condition() != null) {
                predicates.add(builder.equal(root.get("condition"), criteria.condition()));
            }
            if (criteria.saleStatus() != null
                    && criteria.saleStatus() != SaleStatus.HIDDEN
                    && criteria.saleStatus() != SaleStatus.DELETED) {
                predicates.add(builder.equal(root.get("saleStatus"), criteria.saleStatus()));
            }
            if (criteria.tradeMethod() != null) {
                predicates.add(builder.or(
                        builder.equal(root.get("tradeMethod"), criteria.tradeMethod()),
                        builder.equal(root.get("tradeMethod"), com.tinysecondhand.marketplace.product.entity.TradeMethod.BOTH)));
            }
            if (criteria.region() != null && !criteria.region().isBlank()) {
                predicates.add(builder.like(root.get("region"), criteria.region().trim() + "%"));
            }
            if (criteria.latitude() != null && criteria.longitude() != null
                    && criteria.radiusKm() != null && criteria.radiusKm() > 0) {
                double radius = Math.min(criteria.radiusKm(), 100.0);
                double latitudeDelta = radius / 111.0;
                double cosine = Math.max(0.2, Math.cos(Math.toRadians(criteria.latitude().doubleValue())));
                double longitudeDelta = radius / (111.0 * cosine);
                predicates.add(builder.between(
                        root.get("latitude"),
                        criteria.latitude().subtract(java.math.BigDecimal.valueOf(latitudeDelta)),
                        criteria.latitude().add(java.math.BigDecimal.valueOf(latitudeDelta))));
                predicates.add(builder.between(
                        root.get("longitude"),
                        criteria.longitude().subtract(java.math.BigDecimal.valueOf(longitudeDelta)),
                        criteria.longitude().add(java.math.BigDecimal.valueOf(longitudeDelta))));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        Page<Product> result = products.findAll(specification, PageRequest.of(page, size, sort));
        Map<Long, String> thumbnails = thumbnails(result.getContent());
        return result.map(product -> summary(product, thumbnails.get(product.getId())));
    }

    @Transactional(readOnly = true)
    public List<ProductDtos.ProductSummary> mine(Long sellerId) {
        List<Product> result = products.findAllBySellerIdAndSaleStatusNotOrderByCreatedAtDesc(
                sellerId, SaleStatus.DELETED, PageRequest.of(0, 100));
        return summaries(result);
    }

    @Transactional
    public ProductDtos.ImageResponse upload(
            Long productId, Long actorId, MultipartFile file, boolean primary) {
        Product product = requireOwned(productId, actorId);
        ensureNoProtectedTransaction(product);
        long count = images.countByProductId(productId);
        if (count >= maxImages) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "상품 이미지는 최대 " + maxImages + "장까지 등록할 수 있습니다.");
        }
        ImageUploadService.UploadedImage stored = uploads.upload(file);
        ProductImage image = new ProductImage(
                product,
                stored.key(),
                stored.originalFilename(),
                stored.contentType(),
                stored.size(),
                stored.imageUrl(),
                stored.thumbnailUrl(),
                (int) count,
                primary || count == 0);
        if (image.isPrimary()) {
            images.findAllByProductIdOrderBySortOrderAsc(productId).forEach(existing -> existing.setPrimary(false));
        }
        try {
            images.saveAndFlush(image);
            return map(image);
        } catch (RuntimeException exception) {
            uploads.delete(stored.key(), stored.thumbnailKey());
            throw exception;
        }
    }

    @Transactional
    public void deleteImage(Long productId, Long imageId, Long actorId) {
        Product product = requireOwned(productId, actorId);
        ensureNoProtectedTransaction(product);
        ProductImage image = images.findById(imageId)
                .filter(value -> value.getProduct().getId().equals(productId))
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        String thumbnailKey = thumbnailKey(image);
        boolean wasPrimary = image.isPrimary();
        images.delete(image);
        images.flush();
        List<ProductImage> remaining = images.findAllByProductIdOrderBySortOrderAsc(productId);
        for (int index = 0; index < remaining.size(); index++) {
            remaining.get(index).reorder(index);
        }
        if (wasPrimary && !remaining.isEmpty()) {
            remaining.forEach(value -> value.setPrimary(false));
            remaining.getFirst().setPrimary(true);
        }
        deleteAfterCommit(image.getStorageKey(), thumbnailKey);
    }

    @Transactional
    public List<ProductDtos.ImageResponse> reorderImages(
            Long productId, Long actorId, ProductDtos.ImageOrderRequest request) {
        Product product = requireOwned(productId, actorId);
        ensureNoProtectedTransaction(product);
        List<ProductImage> current = images.findAllByProductIdOrderBySortOrderAsc(productId);
        Set<Long> currentIds = current.stream().map(ProductImage::getId).collect(java.util.stream.Collectors.toSet());
        Set<Long> requestedIds = new java.util.HashSet<>(request.imageIds());
        if (currentIds.isEmpty()
                || requestedIds.size() != request.imageIds().size()
                || !currentIds.equals(requestedIds)
                || !requestedIds.contains(request.primaryImageId())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "현재 상품의 모든 이미지를 중복 없이 지정해야 합니다.");
        }
        java.util.Map<Long, ProductImage> byId = current.stream()
                .collect(java.util.stream.Collectors.toMap(ProductImage::getId, image -> image));
        for (int index = 0; index < request.imageIds().size(); index++) {
            ProductImage image = byId.get(request.imageIds().get(index));
            image.reorder(index);
            image.setPrimary(image.getId().equals(request.primaryImageId()));
        }
        return request.imageIds().stream().map(byId::get).map(this::map).toList();
    }

    @Transactional
    public ProductDtos.FavoriteResponse favorite(Long userId, Long productId) {
        Product product = requireProduct(productId);
        if (favorites.existsByUserIdAndProductId(userId, productId)) {
            return new ProductDtos.FavoriteResponse(true, product.getFavoriteCount());
        }
        favorites.saveAndFlush(new Favorite(requireUser(userId), product));
        products.incrementFavoriteCount(productId);
        long count = product.getFavoriteCount() + 1;
        return new ProductDtos.FavoriteResponse(true, count);
    }

    @Transactional
    public ProductDtos.FavoriteResponse unfavorite(Long userId, Long productId) {
        Product product = requireProduct(productId);
        favorites.findByUserIdAndProductId(userId, productId).ifPresent(favorite -> {
            favorites.delete(favorite);
            products.decrementFavoriteCount(productId);
        });
        return new ProductDtos.FavoriteResponse(false, Math.max(0, product.getFavoriteCount() - 1));
    }

    @Transactional(readOnly = true)
    public Page<ProductDtos.ProductSummary> favorites(Long userId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 50)),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Favorite> result = favorites.findAllByUserId(userId, pageable);
        Map<Long, String> thumbnails = thumbnails(
                result.getContent().stream().map(Favorite::getProduct).toList());
        return result.map(favorite -> summary(
                favorite.getProduct(), thumbnails.get(favorite.getProduct().getId())));
    }

    public Product requireProduct(Long id) {
        return products.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private Product requireOwned(Long id, Long actorId) {
        Product product = requireProduct(id);
        if (!product.getSeller().getId().equals(actorId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        return product;
    }

    private User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private Category requireCategory(Long id) {
        return categories.findById(id)
                .filter(Category::isEnabled)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private void ensureNoProtectedTransaction(Product product) {
        if (product.getSaleStatus() == SaleStatus.RESERVED
                || transactions.existsByProductIdAndStatusIn(
                        product.getId(), PROTECTED_TRADE_STATUSES)) {
            throw new BusinessException(
                    ErrorCode.INVALID_STATE,
                    "진행 중인 거래를 먼저 취소하거나 완료한 뒤 상품 정보를 변경해 주세요.");
        }
    }

    private String thumbnailKey(ProductImage image) {
        return image.getThumbnailUrl() == null
                ? null
                : image.getThumbnailUrl().substring(image.getThumbnailUrl().lastIndexOf('/') + 1);
    }

    private void deleteAfterCommit(String key, String thumbnailKey) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            uploads.delete(key, thumbnailKey);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                uploads.delete(key, thumbnailKey);
            }
        });
    }

    private ProductDtos.ProductDetail map(Product product, Long viewerId) {
        List<ProductImage> productImages = images.findAllByProductIdOrderBySortOrderAsc(product.getId());
        boolean favorite = viewerId != null && favorites.existsByUserIdAndProductId(viewerId, product.getId());
        return new ProductDtos.ProductDetail(
                product.getId(),
                product.getSeller().getId(),
                product.getSeller().getNickname(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getTitle(),
                product.getDescription(),
                product.getPrice(),
                product.getCondition(),
                product.getSaleStatus(),
                product.getRegion(),
                product.getTradeMethod(),
                product.isShippingFeeIncluded(),
                product.getViewCount(),
                product.getFavoriteCount(),
                favorite,
                productImages.stream().map(this::map).toList(),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }

    public ProductDtos.ProductSummary summary(Product product) {
        return summary(product, thumbnails(List.of(product)).get(product.getId()));
    }

    public List<ProductDtos.ProductSummary> summaries(List<Product> products) {
        Map<Long, String> thumbnails = thumbnails(products);
        return products.stream()
                .map(product -> summary(product, thumbnails.get(product.getId())))
                .toList();
    }

    private ProductDtos.ProductSummary summary(Product product, String thumbnail) {
        return new ProductDtos.ProductSummary(
                product.getId(),
                product.getTitle(),
                product.getPrice(),
                product.getCondition(),
                product.getSaleStatus(),
                product.getRegion(),
                product.getTradeMethod(),
                product.getViewCount(),
                product.getFavoriteCount(),
                thumbnail,
                product.getCreatedAt());
    }

    private Map<Long, String> thumbnails(List<Product> productList) {
        List<Long> ids = productList.stream().map(Product::getId).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, ProductImage> selected = new LinkedHashMap<>();
        for (ProductImage image : images.findAllByProductIdInOrderByProductIdAscSortOrderAsc(ids)) {
            ProductImage current = selected.get(image.getProduct().getId());
            if (current == null || (!current.isPrimary() && image.isPrimary())) {
                selected.put(image.getProduct().getId(), image);
            }
        }
        Map<Long, String> result = new LinkedHashMap<>();
        selected.forEach((id, image) -> result.put(
                id,
                image.getThumbnailUrl() == null ? image.getImageUrl() : image.getThumbnailUrl()));
        return result;
    }

    private ProductDtos.ImageResponse map(ProductImage image) {
        return new ProductDtos.ImageResponse(
                image.getId(),
                image.getImageUrl(),
                image.getThumbnailUrl(),
                image.getSortOrder(),
                image.isPrimary());
    }

    private void notifyFavoriteChanges(Product product, long previousPrice, SaleStatus previousStatus) {
        if (previousPrice == product.getPrice() && previousStatus == product.getSaleStatus()) {
            return;
        }
        for (Favorite favorite : favorites.findAllByProductId(product.getId())) {
            if (previousPrice != product.getPrice()) {
                notifications.send(favorite.getUser().getId(), "FAVORITE_PRICE_CHANGED",
                        "찜한 상품의 가격이 변경되었습니다.",
                        product.getTitle() + " · " + previousPrice + "원 → " + product.getPrice() + "원",
                        "/products/" + product.getId());
            }
            if (previousStatus != product.getSaleStatus()) {
                notifications.send(favorite.getUser().getId(), "FAVORITE_STATUS_CHANGED",
                        "찜한 상품의 판매 상태가 변경되었습니다.",
                        product.getTitle() + " · " + product.getSaleStatus().name(),
                        "/products/" + product.getId());
            }
        }
    }
}
