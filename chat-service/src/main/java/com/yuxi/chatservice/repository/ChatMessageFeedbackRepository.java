package com.yuxi.chatservice.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.chatservice.entity.ChatMessageFeedback;

@Repository
public interface ChatMessageFeedbackRepository extends JpaRepository<ChatMessageFeedback, Long> {

    Optional<ChatMessageFeedback> findByMessageIdAndUserId(String messageId, Integer userId);
}
