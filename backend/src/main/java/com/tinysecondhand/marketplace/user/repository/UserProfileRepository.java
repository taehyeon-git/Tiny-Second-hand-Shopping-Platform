package com.tinysecondhand.marketplace.user.repository;

import com.tinysecondhand.marketplace.user.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {}
