package com.tinysecondhand.marketplace.user.repository;

import com.tinysecondhand.marketplace.user.entity.User;
import com.tinysecondhand.marketplace.user.entity.UserStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByLoginIdIgnoreCaseOrEmailIgnoreCase(String loginId, String email);
    Optional<User> findByEmailIgnoreCase(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where lower(u.email) = lower(:email)")
    Optional<User> findByEmailIgnoreCaseForUpdate(@Param("email") String email);

    boolean existsByEmailIgnoreCase(String email);
    boolean existsByLoginIdIgnoreCase(String loginId);
    boolean existsByNicknameIgnoreCase(String nickname);
    long countByStatus(UserStatus status);

    @Query("""
            select u from User u
            where :query = '' or lower(u.email) like lower(concat('%', :query, '%'))
              or lower(u.loginId) like lower(concat('%', :query, '%'))
              or lower(u.nickname) like lower(concat('%', :query, '%'))
            order by u.createdAt desc
            """)
    Page<User> searchAdmin(@Param("query") String query, Pageable pageable);
}
