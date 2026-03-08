package com.yuxi.chatservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.yuxi.chatservice.entity.ChatMessage;

/**
 * Chat Message Repository
 */
@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, String> {
    
    Page<ChatMessage> findBySessionIdOrderByCreatedAtAsc(String sessionId, Pageable pageable);
    
    List<ChatMessage> findBySessionIdOrderByCreatedAtAsc(String sessionId);
    
    long countBySessionId(String sessionId);

    Optional<ChatMessage> findTopBySessionIdOrderByCreatedAtDesc(String sessionId);
    
    void deleteBySessionId(String sessionId);
    
    @Query("SELECT m FROM ChatMessage m WHERE m.sessionId = :sessionId ORDER BY m.createdAt DESC LIMIT 1")
    ChatMessage findLastMessageBySessionId(@Param("sessionId") String sessionId);
}
