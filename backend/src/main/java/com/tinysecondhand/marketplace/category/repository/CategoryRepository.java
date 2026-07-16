package com.tinysecondhand.marketplace.category.repository;

import com.tinysecondhand.marketplace.category.entity.Category;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findAllByEnabledTrueOrderBySortOrderAsc();
}
