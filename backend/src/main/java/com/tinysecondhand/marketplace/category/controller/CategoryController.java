package com.tinysecondhand.marketplace.category.controller;

import com.tinysecondhand.marketplace.category.repository.CategoryRepository;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
    private final CategoryRepository categories;

    public CategoryController(CategoryRepository categories) {
        this.categories = categories;
    }

    @GetMapping
    public List<CategoryResponse> categories() {
        return categories.findAllByEnabledTrueOrderBySortOrderAsc().stream()
                .map(category -> new CategoryResponse(
                        category.getId(), category.getName(), category.getSlug()))
                .toList();
    }

    public record CategoryResponse(Long id, String name, String slug) {}
}
