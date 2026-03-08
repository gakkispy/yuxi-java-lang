package com.yuxi.api.chat;

import java.util.concurrent.CompletableFuture;

import com.yuxi.api.chat.dto.ChatHistoryRequest;
import com.yuxi.api.chat.dto.ChatHistoryResponse;
import com.yuxi.api.chat.dto.CreateSessionRequest;
import com.yuxi.api.chat.dto.CreateSessionResponse;
import com.yuxi.api.chat.dto.DeleteSessionRequest;
import com.yuxi.api.chat.dto.DeleteSessionResponse;
import com.yuxi.api.chat.dto.ListSessionsRequest;
import com.yuxi.api.chat.dto.ListSessionsResponse;
import com.yuxi.api.chat.dto.StreamChatRequest;
import com.yuxi.api.chat.dto.StreamChatResponse;
import com.yuxi.api.chat.dto.UpdateSessionRequest;
import com.yuxi.api.chat.dto.UpdateSessionResponse;

/**
 * Chat Service Interface
 * Supports both synchronous and asynchronous (streaming) operations
 */
public interface ChatService {
    
    /**
     * Create a new chat session
     */
    CreateSessionResponse createSession(CreateSessionRequest request);
    
    /**
     * Send a chat message and get streaming response
     * Returns CompletableFuture for async processing
     */
    CompletableFuture<StreamChatResponse> streamChat(StreamChatRequest request);
    
    /**
     * Get chat history for a session
     */
    ChatHistoryResponse getHistory(ChatHistoryRequest request);
    
    /**
     * Delete a chat session
     */
    DeleteSessionResponse deleteSession(DeleteSessionRequest request);
    
    /**
     * List user's chat sessions
     */
    ListSessionsResponse listSessions(ListSessionsRequest request);
    
    /**
     * Update session title
     */
    UpdateSessionResponse updateSession(UpdateSessionRequest request);
}
