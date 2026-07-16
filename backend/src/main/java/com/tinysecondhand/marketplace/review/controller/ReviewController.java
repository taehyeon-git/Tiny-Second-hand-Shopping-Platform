package com.tinysecondhand.marketplace.review.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.review.dto.ReviewDtos;
import com.tinysecondhand.marketplace.review.service.ReviewService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {
    private final ReviewService reviews;

    public ReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDtos.ReviewResponse create(@Valid @RequestBody ReviewDtos.ReviewRequest request) {
        return reviews.create(CurrentUser.require().id(), request);
    }

    @GetMapping("/users/{userId}")
    public List<ReviewDtos.ReviewResponse> forUser(@PathVariable Long userId) {
        return reviews.forUser(userId);
    }
}
