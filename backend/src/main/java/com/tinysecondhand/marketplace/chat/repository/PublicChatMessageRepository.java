package com.tinysecondhand.marketplace.chat.repository;

import com.tinysecondhand.marketplace.chat.entity.PublicChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublicChatMessageRepository extends JpaRepository<PublicChatMessage, Long> {
    Page<PublicChatMessage> findAllByChannelId(Long channelId, Pageable pageable);
}
