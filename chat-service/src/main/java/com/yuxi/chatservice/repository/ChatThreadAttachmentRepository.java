package com.yuxi.chatservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.chatservice.entity.ChatThreadAttachment;

@Repository
public interface ChatThreadAttachmentRepository extends JpaRepository<ChatThreadAttachment, Long> {

    List<ChatThreadAttachment> findByThreadIdAndUserIdOrderByCreatedAtAsc(String threadId, Integer userId);

    List<ChatThreadAttachment> findByThreadIdAndUserIdOrderByCreatedAtDesc(String threadId, Integer userId);

    Optional<ChatThreadAttachment> findByThreadIdAndFileIdAndUserId(String threadId, String fileId, Integer userId);
}
