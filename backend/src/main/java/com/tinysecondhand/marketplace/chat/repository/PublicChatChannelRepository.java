package com.tinysecondhand.marketplace.chat.repository;

import com.tinysecondhand.marketplace.chat.entity.PublicChatChannel;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublicChatChannelRepository extends JpaRepository<PublicChatChannel, Long> {}
