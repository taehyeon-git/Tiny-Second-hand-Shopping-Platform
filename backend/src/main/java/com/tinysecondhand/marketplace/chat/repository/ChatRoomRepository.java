package com.tinysecondhand.marketplace.chat.repository;

import com.tinysecondhand.marketplace.chat.entity.ChatRoom;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
    Optional<ChatRoom> findByProductIdAndBuyerIdAndSellerId(
            Long productId, Long buyerId, Long sellerId);

    @Query("""
            select r from ChatRoom r
            where (r.buyer.id = :userId or r.seller.id = :userId) and r.active = true
            order by coalesce(r.lastMessageAt, r.createdAt) desc
            """)
    List<ChatRoom> findMine(@Param("userId") Long userId);
}
