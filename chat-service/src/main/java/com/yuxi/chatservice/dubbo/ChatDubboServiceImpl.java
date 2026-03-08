package com.yuxi.chatservice.dubbo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.api.chat.ChatService;
import com.yuxi.api.chat.dto.ChatHistoryRequest;
import com.yuxi.api.chat.dto.ChatHistoryResponse;
import com.yuxi.api.chat.dto.CreateSessionRequest;
import com.yuxi.api.chat.dto.CreateSessionResponse;
import com.yuxi.api.chat.dto.DeleteSessionRequest;
import com.yuxi.api.chat.dto.DeleteSessionResponse;
import com.yuxi.api.chat.dto.ListSessionsRequest;
import com.yuxi.api.chat.dto.ListSessionsResponse;
import com.yuxi.api.chat.dto.MessageInfo;
import com.yuxi.api.chat.dto.SessionInfo;
import com.yuxi.api.chat.dto.StreamChatRequest;
import com.yuxi.api.chat.dto.StreamChatResponse;
import com.yuxi.api.chat.dto.UpdateSessionRequest;
import com.yuxi.api.chat.dto.UpdateSessionResponse;
import com.yuxi.api.common.PaginationMeta;
import com.yuxi.api.common.Status;
import com.yuxi.chatservice.dto.MessageInfoDto;
import com.yuxi.chatservice.dto.SessionResponseDto;
import com.yuxi.chatservice.entity.ChatSession;
import com.yuxi.chatservice.repository.ChatMessageRepository;
import com.yuxi.chatservice.repository.ChatSessionRepository;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Chat Dubbo Service Implementation
 */
@Slf4j
@DubboService(version = "1.0.0", group = "yuxi-know")
@RequiredArgsConstructor
public class ChatDubboServiceImpl implements ChatService {
    
    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final com.yuxi.chatservice.service.SessionService sessionService;
    private final com.yuxi.chatservice.service.ChatService internalChatService;
    private final ObjectMapper objectMapper;
    private final ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();
    
    @Override
    @Transactional
    public CreateSessionResponse createSession(CreateSessionRequest request) {
        try {
            log.info("Creating session: userId={}, agentId={}", request.getUserId(), request.getAgentId());
            
            com.yuxi.chatservice.dto.CreateSessionRequest internalRequest = new com.yuxi.chatservice.dto.CreateSessionRequest();
            internalRequest.setUserId(Integer.parseInt(request.getUserId()));
            internalRequest.setAgentId(request.getAgentId());
            internalRequest.setTitle(request.getTitle() != null ? request.getTitle() : "New Chat");
            internalRequest.setConfig(request.getConfig());
            
            SessionResponseDto sessionDto = sessionService.createSession(internalRequest);
            
            CreateSessionResponse response = new CreateSessionResponse();
            response.setStatus(Status.success());
            response.setSessionId(sessionDto.getSessionId());
            response.setTitle(sessionDto.getTitle());
            response.setAgentId(sessionDto.getAgentId());
            response.setCreatedAt(sessionDto.getCreatedAt() != null ? sessionDto.getCreatedAt().toString() : null);
            
            log.info("Session created successfully: sessionId={}", sessionDto.getSessionId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error creating session: {}", e.getMessage());
            CreateSessionResponse response = new CreateSessionResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error creating session", e);
            CreateSessionResponse response = new CreateSessionResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(),"Failed to create session: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public CompletableFuture<StreamChatResponse> streamChat(StreamChatRequest request) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.info("Streaming chat: sessionId={}, userId={}", request.getSessionId(), request.getUserId());
                
                // Validate session
                ChatSession session = chatSessionRepository.findBySessionIdAndUserId(
                    request.getSessionId(), 
                    Integer.parseInt(request.getUserId())
                ).orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
                
                // Save user message
                String userMessageId = internalChatService.saveUserMessage(request.getSessionId(), request.getMessage());
                
                // TODO: Call Agent Service via Dubbo for actual LLM response
                // For now, return mock response
                String mockResponse = "Mock response to: " + request.getMessage();
                
                // Save assistant message
                String assistantMessageId = internalChatService.saveAssistantMessage(
                    request.getSessionId(),
                    mockResponse,
                    new ArrayList<>()
                );
                
                // Build response
                StreamChatResponse response = new StreamChatResponse();
                response.setStatus(Status.success());
                response.setMessageId(assistantMessageId);
                response.setContent(mockResponse);
                response.setRole("assistant");
                response.setIsComplete(true);
                response.setSources(new ArrayList<>());
                
                log.info("Chat streamed successfully: sessionId={}, messageId={}", request.getSessionId(), assistantMessageId);
                return response;
                
            } catch (BusinessException e) {
                log.error("Business error in streaming chat: {}", e.getMessage());
                StreamChatResponse response = new StreamChatResponse();
                response.setStatus(Status.error(e.getCode(), e.getMessage()));
                response.setIsComplete(true);
                return response;
            } catch (Exception e) {
                log.error("Error in streaming chat", e);
                StreamChatResponse response = new StreamChatResponse();
                response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(),"Failed to stream chat: " + e.getMessage()));
                response.setIsComplete(true);
                return response;
            }
        }, executorService);
    }
    
    @Override
    public ChatHistoryResponse getHistory(ChatHistoryRequest request) {
        try {
            log.info("Getting chat history: sessionId={}, userId={}", request.getSessionId(), request.getUserId());
            
            // Validate session
            chatSessionRepository.findBySessionIdAndUserId(
                request.getSessionId(),
                Integer.parseInt(request.getUserId())
            ).orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
            
            // Get messages
            List<MessageInfoDto> messages = internalChatService.getChatHistory(
                request.getSessionId(),
                Integer.parseInt(request.getUserId())
            );
            
            // Convert to API DTOs
            List<MessageInfo> messageInfos = messages.stream()
                .map(msg -> {
                    MessageInfo info = new MessageInfo();
                    info.setMessageId(msg.getMessageId());
                    info.setRole(msg.getRole());
                    info.setContent(msg.getContent());
                    info.setCreatedAt(msg.getCreatedAt() != null ? msg.getCreatedAt().toString() : null);
                    info.setSources(msg.getSources() != null ? msg.getSources() : new ArrayList<>());
                    return info;
                })
                .toList();
            
            ChatHistoryResponse response = new ChatHistoryResponse();
            response.setStatus(Status.success());
            response.setMessages(messageInfos);
            
            log.info("Retrieved {} messages for session {}", messageInfos.size(), request.getSessionId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error getting history: {}", e.getMessage());
            ChatHistoryResponse response = new ChatHistoryResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            response.setMessages(new ArrayList<>());
            return response;
        } catch (Exception e) {
            log.error("Error getting chat history", e);
            ChatHistoryResponse response = new ChatHistoryResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(),"Failed to get chat history: " + e.getMessage()));
            response.setMessages(new ArrayList<>());
            return response;
        }
    }
    
    @Override
    @Transactional
    public DeleteSessionResponse deleteSession(DeleteSessionRequest request) {
        try {
            log.info("Deleting session: sessionId={}, userId={}", request.getSessionId(), request.getUserId());
            
            sessionService.deleteSession(request.getSessionId(), Integer.parseInt(request.getUserId()));
            
            DeleteSessionResponse response = new DeleteSessionResponse();
            response.setStatus(Status.success());
            
            log.info("Session deleted successfully: sessionId={}", request.getSessionId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error deleting session: {}", e.getMessage());
            DeleteSessionResponse response = new DeleteSessionResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error deleting session", e);
            DeleteSessionResponse response = new DeleteSessionResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(),"Failed to delete session: " + e.getMessage()));
            return response;
        }
    }
    
    @Override
    public ListSessionsResponse listSessions(ListSessionsRequest request) {
        try {
            log.info("Listing sessions: userId={}, page={}, pageSize={}", 
                request.getUserId(), request.getPage(), request.getPageSize());
            
            int page = request.getPage() != null ? request.getPage() - 1 : 0;
            int pageSize = request.getPageSize() != null ? request.getPageSize() : 20;
            
            Pageable pageable = PageRequest.of(page, pageSize, Sort.by(Sort.Direction.DESC, "updatedAt"));
            Page<ChatSession> sessionPage = chatSessionRepository.findByUserIdOrderByUpdatedAtDesc(
                Integer.parseInt(request.getUserId()),
                pageable
            );
            
            List<SessionInfo> sessions = sessionPage.getContent().stream()
                .map(session -> {
                    SessionInfo info = new SessionInfo();
                    info.setSessionId(session.getSessionId());
                    info.setUserId(session.getUserId().toString());
                    info.setAgentId(session.getAgentId());
                    info.setTitle(session.getTitle());
                    info.setLastMessage(session.getLastMessage());
                    info.setCreatedAt(session.getCreatedAt() != null ? session.getCreatedAt().toString() : null);
                    info.setUpdatedAt(session.getUpdatedAt() != null ? session.getUpdatedAt().toString() : null);
                    return info;
                })
                .toList();
            
            PaginationMeta pagination = new PaginationMeta();
            pagination.setPage(sessionPage.getNumber() + 1);
            pagination.setPageSize(sessionPage.getSize());
            pagination.setTotal((long) sessionPage.getTotalElements());
            pagination.setTotalPages(sessionPage.getTotalPages());
            
            ListSessionsResponse response = new ListSessionsResponse();
            response.setStatus(Status.success());
            response.setSessions(sessions);
            response.setPagination(pagination);
            
            log.info("Retrieved {} sessions for user {}", sessions.size(), request.getUserId());
            return response;
            
        } catch (Exception e) {
            log.error("Error listing sessions", e);
            ListSessionsResponse response = new ListSessionsResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(),"Failed to list sessions: " + e.getMessage()));
            response.setSessions(new ArrayList<>());
            return response;
        }
    }
    
    @Override
    @Transactional
    public UpdateSessionResponse updateSession(UpdateSessionRequest request) {
        try {
            log.info("Updating session: sessionId={}, title={}", request.getSessionId(), request.getTitle());
            
            ChatSession session = chatSessionRepository.findBySessionIdAndUserId(
                request.getSessionId(),
                Integer.parseInt(request.getUserId())
            ).orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
            
            if (request.getTitle() != null) {
                session.setTitle(request.getTitle());
            }
            
            chatSessionRepository.save(session);
            
            UpdateSessionResponse response = new UpdateSessionResponse();
            response.setStatus(Status.success());
            
            log.info("Session updated successfully: sessionId={}", request.getSessionId());
            return response;
            
        } catch (BusinessException e) {
            log.error("Business error updating session: {}", e.getMessage());
            UpdateSessionResponse response = new UpdateSessionResponse();
            response.setStatus(Status.error(e.getCode(), e.getMessage()));
            return response;
        } catch (Exception e) {
            log.error("Error updating session", e);
            UpdateSessionResponse response = new UpdateSessionResponse();
            response.setStatus(Status.error(ErrorCode.SYSTEM_ERROR.getCode(),"Failed to update session: " + e.getMessage()));
            return response;
        }
    }
}
