package com.tinysecondhand.marketplace.review.service;

import com.tinysecondhand.marketplace.common.error.BusinessException;
import com.tinysecondhand.marketplace.common.error.ErrorCode;
import com.tinysecondhand.marketplace.review.dto.ReviewDtos;
import com.tinysecondhand.marketplace.review.entity.Review;
import com.tinysecondhand.marketplace.review.repository.ReviewRepository;
import com.tinysecondhand.marketplace.trade.entity.TradeStatus;
import com.tinysecondhand.marketplace.trade.entity.TradeTransaction;
import com.tinysecondhand.marketplace.trade.repository.TradeTransactionRepository;
import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserProfile;
import com.tinysecondhand.marketplace.user.repository.UserProfileRepository;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {
    private final ReviewRepository reviews;
    private final TradeTransactionRepository transactions;
    private final UserRepository users;
    private final UserProfileRepository profiles;

    public ReviewService(
            ReviewRepository reviews,
            TradeTransactionRepository transactions,
            UserRepository users,
            UserProfileRepository profiles) {
        this.reviews = reviews;
        this.transactions = transactions;
        this.users = users;
        this.profiles = profiles;
    }

    @Transactional
    public ReviewDtos.ReviewResponse create(Long reviewerId, ReviewDtos.ReviewRequest request) {
        TradeTransaction transaction = transactions.findById(request.transactionId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        if (transaction.getStatus() != TradeStatus.COMPLETED || !transaction.isParty(reviewerId)) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
        if (reviews.existsByTransactionIdAndReviewerId(transaction.getId(), reviewerId)) {
            throw new BusinessException(ErrorCode.DUPLICATE_RESOURCE);
        }
        User reviewer = requireUser(reviewerId);
        User reviewee = transaction.getBuyer().getId().equals(reviewerId)
                ? transaction.getSeller() : transaction.getBuyer();
        Review review = reviews.save(new Review(
                transaction, reviewer, reviewee, request.rating(), sanitize(request.content())));
        updateRating(reviewee.getId());
        return map(review);
    }

    @Transactional(readOnly = true)
    public List<ReviewDtos.ReviewResponse> forUser(Long userId) {
        return reviews.findAllByRevieweeIdOrderByCreatedAtDesc(userId).stream()
                .filter(Review::isVisible)
                .map(this::map)
                .toList();
    }

    @Transactional
    public void hide(Long reviewId) {
        Review review = reviews.findById(reviewId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        review.hide();
        updateRating(review.getReviewee().getId());
    }

    @Transactional
    public void moderate(Long reviewId, String action) {
        Review review = reviews.findById(reviewId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        switch (action.toUpperCase()) {
            case "HIDE" -> review.hide();
            case "UNHIDE" -> review.unhide();
            case "DELETE" -> review.delete();
            default -> throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }
        updateRating(review.getReviewee().getId());
    }

    private void updateRating(Long userId) {
        UserProfile profile = profiles.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        double average = reviews.averageVisibleRating(userId) == null ? 0 : reviews.averageVisibleRating(userId);
        int count = Math.toIntExact(reviews.countByRevieweeIdAndHiddenAtIsNullAndDeletedAtIsNull(userId));
        profile.updateRating(BigDecimal.valueOf(average).setScale(2, RoundingMode.HALF_UP), count);
    }

    private User requireUser(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
    }

    private String sanitize(String value) {
        String cleaned = value.strip()
                .replaceAll("(?i)(\\b01[016789][- ]?[0-9]{3,4}[- ]?[0-9]{4}\\b)", "[연락처 숨김]")
                .replace("\u0000", "");
        if (cleaned.contains("<script") || cleaned.contains("javascript:")) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "허용되지 않은 내용이 포함되어 있습니다.");
        }
        return cleaned;
    }

    private ReviewDtos.ReviewResponse map(Review review) {
        return new ReviewDtos.ReviewResponse(
                review.getId(),
                review.getTransaction().getId(),
                review.getReviewer().getId(),
                review.getReviewer().getNickname(),
                review.getReviewee().getId(),
                review.getRating(),
                review.getContent(),
                review.getCreatedAt());
    }
}
