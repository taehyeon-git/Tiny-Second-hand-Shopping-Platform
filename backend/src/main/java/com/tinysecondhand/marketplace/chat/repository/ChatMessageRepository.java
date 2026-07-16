package com.tinysecondhand.marketplace.chat.repository;

import com.tinysecondhand.marketplace.chat.entity.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    Page<ChatMessage> findAllByRoomId(Long roomId, Pageable pageable);
    long countByRoomIdAndSenderIdNotAndIdGreaterThan(Long roomId, Long senderId, Long lastReadMessageId);
    Optional<ChatMessage> findTopByRoomIdOrderByIdDesc(Long roomId);
}
