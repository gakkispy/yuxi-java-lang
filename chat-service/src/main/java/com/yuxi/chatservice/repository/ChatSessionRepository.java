package com.yuxi.chatservice.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.yuxi.chatservice.entity.ChatSession;

/**
 * Chat Session Repository
 */
@Repository
public interface ChatSessionRepository extends JpaRepository<ChatSession, String> {
    
    Page<ChatSession> findByUserIdOrderByUpdatedAtDesc(Integer userId, Pageable pageable);

    java.util.List<ChatSession> findByUserIdAndAgentIdOrderByUpdatedAtDesc(Integer userId, String agentId);
    
    Optional<ChatSession> findBySessionIdAndUserId(String sessionId, Integer userId);
    
    long countByUserId(Integer userId);
    
    @Modifying
    @Transactional
    @Query("UPDATE ChatSession s SET s.lastMessage = :lastMessage, s.messageCount = s.messageCount + 1, s.updatedAt = CURRENT_TIMESTAMP WHERE s.sessionId = :sessionId")
    void updateSessionWithNewMessage(@Param("sessionId") String sessionId, 
                                     @Param("lastMessage") String lastMessage);
}
