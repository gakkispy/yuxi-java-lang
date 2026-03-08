package com.yuxi.chatservice.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.api.agent.AgentService;
import com.yuxi.api.agent.dto.LLMMessage;
import com.yuxi.api.agent.dto.StreamCompleteResponse;
import com.yuxi.api.agent.dto.StreamCompleteWithRAGRequest;
import com.yuxi.chatservice.dto.ChatRequestDto;
import com.yuxi.chatservice.dto.ChatResponseDto;
import com.yuxi.chatservice.dto.MessageInfoDto;
import com.yuxi.chatservice.entity.ChatMessage;
import com.yuxi.chatservice.repository.ChatMessageRepository;
import com.yuxi.chatservice.repository.ChatSessionRepository;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.common.util.IdGenerator;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Chat Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ChatService {
    
    private final ChatMessageRepository chatMessageRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatAttachmentService chatAttachmentService;
    private final ObjectMapper objectMapper;
    private final ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();

    @DubboReference(check = false)
    private AgentService agentService;
    
    /**
     * Save user message
     */
    @Transactional
    public String saveUserMessage(String sessionId, String content) {
        String messageId = IdGenerator.uuid();
        
        ChatMessage message = new ChatMessage();
        message.setMessageId(messageId);
        message.setSessionId(sessionId);
        message.setRole("user");
        message.setContent(content);
        
        chatMessageRepository.save(message);
        
        // Update session
        chatSessionRepository.updateSessionWithNewMessage(sessionId, truncate(content, 200));
        
        log.info("User message saved: sessionId={}, messageId={}", sessionId, messageId);
        
        return messageId;
    }
    
    /**
     * Save assistant message
     */
    @Transactional
    public String saveAssistantMessage(String sessionId, String content, List<String> sources) {
        String messageId = IdGenerator.uuid();
        
        ChatMessage message = new ChatMessage();
        message.setMessageId(messageId);
        message.setSessionId(sessionId);
        message.setRole("assistant");
        message.setContent(content);
        
        if (sources != null && !sources.isEmpty()) {
            try {
                message.setSources(objectMapper.writeValueAsString(sources));
            } catch (Exception e) {
                log.warn("Failed to serialize sources: {}", e.getMessage());
            }
        }
        
        chatMessageRepository.save(message);
        
        // Update session
        chatSessionRepository.updateSessionWithNewMessage(sessionId, truncate(content, 200));
        
        log.info("Assistant message saved: sessionId={}, messageId={}", sessionId, messageId);
        
        return messageId;
    }
    
    /**
     * Stream chat with SSE
     */
    @SuppressWarnings("null")
    public SseEmitter streamChat(ChatRequestDto request) {
        SseEmitter emitter = new SseEmitter(120000L); // 120 seconds timeout
        
        // Validate session
        chatSessionRepository.findBySessionIdAndUserId(request.getSessionId(), request.getUserId())
            .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
        
        // Save user message
        saveUserMessage(request.getSessionId(), request.getMessage());
        
        executorService.execute(() -> {
            try {
                // Call Agent Service via Dubbo for actual LLM response
                StreamCompleteWithRAGRequest agentRequest = StreamCompleteWithRAGRequest.builder()
                    .provider(request.getModelProvider())
                    .model(request.getModel() != null ? request.getModel() : request.getModelName())
                    .messages(List.of(LLMMessage.builder()
                        .role("user")
                        .content(request.getMessage())
                        .build()))
                    .sessionId(request.getSessionId())
                    .agentId(request.getAgentId())
                    .knowledgeBaseIds(request.getKnowledgeBaseIds())
                    .attachments(chatAttachmentService.loadAgentAttachments(request.getSessionId(), request.getUserId()))
                    .build();

                StreamCompleteResponse streamResponse = agentService
                    .streamCompleteWithRAG(agentRequest)
                    .get();

                List<String> chunks = streamResponse != null && streamResponse.getChunks() != null
                    ? streamResponse.getChunks()
                    : List.of();

                StringBuilder finalContent = new StringBuilder();
                String assistantMessageId = IdGenerator.uuid();

                for (String rawChunk : chunks) {
                    Map<String, Object> eventPayload;
                    try {
                        eventPayload = objectMapper.readValue(rawChunk, new TypeReference<Map<String, Object>>() {});
                    } catch (Exception ex) {
                        eventPayload = Map.of("type", "data", "content", rawChunk);
                    }

                    String type = String.valueOf(eventPayload.getOrDefault("type", "data"));
                    if ("data".equals(type)) {
                        String token = String.valueOf(eventPayload.getOrDefault("content", ""));
                        finalContent.append(token);
                        ChatResponseDto response = ChatResponseDto.builder()
                            .sessionId(request.getSessionId())
                            .messageId(assistantMessageId)
                            .content(token)
                            .role("assistant")
                            .isComplete(false)
                            .build();
                        emitter.send(SseEmitter.event().name("message").data(objectMapper.writeValueAsString(response)));
                    } else if ("tool_call".equals(type)) {
                        emitter.send(SseEmitter.event().name("tool_call").data(eventPayload));
                    } else if ("source_citation".equals(type)) {
                        emitter.send(SseEmitter.event().name("source").data(eventPayload));
                    } else if ("error".equals(type)) {
                        emitter.send(SseEmitter.event().name("error").data(eventPayload));
                    }
                }

                // Save complete assistant message
                saveAssistantMessage(
                    request.getSessionId(),
                    finalContent.toString(),
                    new ArrayList<>()
                );

                // Send completion event
                ChatResponseDto completeResponse = ChatResponseDto.builder()
                    .sessionId(request.getSessionId())
                    .messageId(assistantMessageId)
                    .content("")
                    .role("assistant")
                    .isComplete(true)
                    .build();
                emitter.send(SseEmitter.event().name("complete").data(objectMapper.writeValueAsString(completeResponse)));
                emitter.complete();

            } catch (Exception e) {
                log.error("Error in streaming chat: {}", e.getMessage(), e);
                emitter.completeWithError(e);
            }
        });
        
        return emitter;
    }
    
    /**
     * Get chat history
     */
    public List<MessageInfoDto> getChatHistory(String sessionId, Integer userId) {
        // Validate session ownership
        chatSessionRepository.findBySessionIdAndUserId(sessionId, userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
        
        List<ChatMessage> messages = chatMessageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        
        return messages.stream()
            .map(this::toMessageDto)
            .toList();
    }
    
    /**
     * Delete session messages
     */
    @Transactional
    public void deleteSessionMessages(String sessionId) {
        chatMessageRepository.deleteBySessionId(sessionId);
        log.info("Session messages deleted: sessionId={}", sessionId);
    }
    
    /**
     * Convert message to DTO
     */
    private MessageInfoDto toMessageDto(ChatMessage message) {
        List<String> sources = new ArrayList<>();
        if (message.getSources() != null) {
            try {
                sources = objectMapper.readValue(message.getSources(), new TypeReference<List<String>>() {});
            } catch (Exception e) {
                log.warn("Failed to parse sources: {}", e.getMessage());
            }
        }
        
        return MessageInfoDto.builder()
            .messageId(message.getMessageId())
            .role(message.getRole())
            .content(message.getContent())
            .sources(sources)
            .createdAt(message.getCreatedAt())
            .build();
    }
    
    /**
     * Truncate string to max length
     */
    private String truncate(String text, int maxLength) {
        if (text == null) return null;
        return text.length() > maxLength ? text.substring(0, maxLength) + "..." : text;
    }
}
