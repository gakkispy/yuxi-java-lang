package com.yuxi.chatservice.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.yuxi.chatservice.dto.CreateSessionRequest;
import com.yuxi.chatservice.dto.SessionResponseDto;
import com.yuxi.chatservice.entity.ChatSession;
import com.yuxi.chatservice.repository.ChatSessionRepository;
import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.common.util.IdGenerator;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Session Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
@SuppressWarnings("null")
public class SessionService {
    
    private final ChatSessionRepository chatSessionRepository;
    private final ChatService chatService;
    
    /**
     * Create session
     */
    @Transactional
    public SessionResponseDto createSession(CreateSessionRequest request) {
        String sessionId = IdGenerator.uuid();
        
        ChatSession session = new ChatSession();
        session.setSessionId(sessionId);
        session.setUserId(request.getUserId());
        session.setAgentId(request.getAgentId());
        session.setTitle(request.getTitle() != null ? request.getTitle() : "New Chat");
        session.setMessageCount(0);
        
        session = chatSessionRepository.save(java.util.Objects.requireNonNull(session));
        
        log.info("Session created: sessionId={}, userId={}, agentId={}", 
            sessionId, request.getUserId(), request.getAgentId());
        
        return toDto(session);
    }
    
    /**
     * Get session
     */
    public SessionResponseDto getSession(String sessionId, Integer userId) {
        ChatSession session = chatSessionRepository.findBySessionIdAndUserId(sessionId, userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
        return toDto(session);
    }
    
    /**
     * List sessions
     */
    public PageResponse<SessionResponseDto> listSessions(Integer userId, PageRequest pageRequest) {
        Pageable pageable = pageRequest.toPageable();
        Page<ChatSession> page = chatSessionRepository.findByUserIdOrderByUpdatedAtDesc(userId, pageable);
        
        return PageResponse.<SessionResponseDto>builder()
            .items(page.getContent().stream().map(this::toDto).toList())
            .total(page.getTotalElements())
            .page(page.getNumber() + 1)
            .pageSize(page.getSize())
            .totalPages(page.getTotalPages())
            .build();
    }

    /**
     * List sessions by agent
     */
    public java.util.List<SessionResponseDto> listSessionsByAgent(Integer userId, String agentId) {
        return chatSessionRepository.findByUserIdAndAgentIdOrderByUpdatedAtDesc(userId, agentId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    /**
     * Update session
     */
    @Transactional
    public SessionResponseDto updateSession(String sessionId, Integer userId, String title) {
        ChatSession session = chatSessionRepository.findBySessionIdAndUserId(sessionId, userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));

        if (title != null) {
            session.setTitle(title);
        }

        session = chatSessionRepository.save(session);
        log.info("Session updated: sessionId={}, userId={}", sessionId, userId);
        return toDto(session);
    }
    
    /**
     * Delete session
     */
    @Transactional
    public void deleteSession(String sessionId, Integer userId) {
        ChatSession session = chatSessionRepository.findBySessionIdAndUserId(sessionId, userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
        
        // Delete messages
        chatService.deleteSessionMessages(sessionId);
        
        // Delete session
        chatSessionRepository.delete(java.util.Objects.requireNonNull(session));
        
        log.info("Session deleted: sessionId={}", sessionId);
    }
    
    /**
     * Convert to DTO
     */
    private SessionResponseDto toDto(ChatSession session) {
        return SessionResponseDto.builder()
            .sessionId(session.getSessionId())
            .title(session.getTitle())
            .agentId(session.getAgentId())
            .lastMessage(session.getLastMessage())
            .messageCount(session.getMessageCount())
            .createdAt(session.getCreatedAt())
            .updatedAt(session.getUpdatedAt())
            .build();
    }
}
