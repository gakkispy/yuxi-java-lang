package com.yuxi.agentservice.service;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;

import com.yuxi.agentservice.config.LLMConfig;
import com.yuxi.agentservice.middleware.RuntimeMetadataKeys;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.FluxSink;

/**
 * LLM Service - Handles LLM API calls with multiple provider support
 * 
 * Phase 2 Step 8: LLM Service Implementation
 * Reference: Python implementation src/agents/common/models.py
 * 
 * Supports:
 * - Multiple providers (OpenAI, SiliconFlow, DeepSeek)
 * - Non-streaming and streaming responses
 * - Retry mechanism with Resilience4j
 * - Token counting
 * 
 * Technical Stack:
 * - LangChain4j 1.11.0 (ChatModel, StreamingChatModel)
 * - Resilience4j 2.2.0 (Retry)
 */
@Slf4j
@Service
public class LLMService {
    
    private final LLMConfig llmConfig;
    private final RetryRegistry retryRegistry;
    
    public LLMService(LLMConfig llmConfig) {
        this.llmConfig = llmConfig;
        this.retryRegistry = RetryRegistry.of(RetryConfig.custom()
            .maxAttempts(3)
            .waitDuration(Duration.ofSeconds(1))
            .retryExceptions(Exception.class)
            .build());
    }
    
    /**
     * Generate a non-streaming LLM response with tool support
     * 
     * Phase 2 Step 7.4: Tool-enhanced LLM generation
     * 
     * @param messages Message history (includes system, user, assistant, tool messages)
     * @param provider LLM provider (openai, siliconflow, deepseek), null for default
     * @param model Model name, null for default
     * @param tools Available tools (ToolSpecifications), null for no tools
     * @return LLM response
     */
    public ChatResponse generateWithTools(List<ChatMessage> messages,
            String provider, String model, List<ToolSpecification> tools) {
        log.info("LLM generateWithTools request: provider={}, model={}, message_count={}, tool_count={}", 
            provider, model, messages.size(), tools != null ? tools.size() : 0);
        
        try {
            // Get ChatModel with retry
            Retry retry = retryRegistry.retry("llm-generate-tools");
            ChatModel chatModel = Retry.decorateSupplier(retry,
                () -> getChatModel(provider, model)).get();

            
            ChatRequest.Builder requestBuilder = ChatRequest.builder()
                .messages(messages);

            if (tools != null && !tools.isEmpty()) {
                requestBuilder.toolSpecifications(tools);
            }

            ChatResponse response = chatModel.chat(requestBuilder.build());
            
            // Log tool execution requests if present
            if (response.aiMessage().hasToolExecutionRequests()) {
                List<ToolExecutionRequest> toolRequests = response.aiMessage().toolExecutionRequests();
                log.info("LLM requested {} tool calls", toolRequests.size());
                for (ToolExecutionRequest request : toolRequests) {
                    log.debug("Tool request: name={}, args={}", request.name(), request.arguments());
                }
            }
            
            log.info("LLM generate response: length={}, tokens={}, hasToolCalls={}", 
                response.aiMessage().text() != null ? response.aiMessage().text().length() : 0,
                response.tokenUsage() != null ? response.tokenUsage().totalTokenCount() : "N/A",
                response.aiMessage().hasToolExecutionRequests());
            
            return response;
            
        } catch (Exception e) {
            log.error("LLM generateWithTools failed: {}", e.getMessage(), e);
            throw new RuntimeException("LLM generateWithTools failed: " + e.getMessage(), e);
        }
    }
    
    /**
     * Generate a non-streaming LLM response (simple version without tools)
     * 
     * @param messages Message history
     * @param provider LLM provider, null for default
     * @param model Model name, null for default
     * @return LLM response text
     */
    public String generate(List<ChatMessage> messages, String provider, String model) {
        ChatResponse response = generateWithTools(messages, provider, model, null);
        return response.aiMessage().text();
    }
    
    /**
     * Generate a streaming LLM response
     * 
     * Phase 2 Step 7.3: Real streaming LLM with LangChain4j StreamingChatModel
     * 
     * @param messages Message history
     * @param provider LLM provider, null for default
     * @param model Model name, null for default
     * @param sink FluxSink to emit tokens
     */
    public void streamGenerate(List<ChatMessage> messages, String provider, String model,
            FluxSink<String> sink) {
        streamGenerate(messages, provider, model, null, sink, null);
        }

        /**
         * Generate a streaming LLM response with optional tool specifications.
         */
        public void streamGenerate(List<ChatMessage> messages,
            String provider,
            String model,
            List<ToolSpecification> tools,
            FluxSink<String> sink,
            Consumer<ChatResponse> onComplete) {
        log.info("LLM stream generate request: provider={}, model={}, message_count={}", 
            provider, model, messages.size());
        
        try {
            // Get StreamingChatModel with retry
            Retry retry = retryRegistry.retry("llm-stream");
            StreamingChatModel streamingModel = Retry.decorateSupplier(retry,
                () -> getStreamingChatModel(provider, model)).get();
            
            // Phase 2 Step 7.3: Use LangChain4j StreamingResponseHandler for true token streaming
            final StringBuilder fullResponse = new StringBuilder();

            ChatRequest.Builder requestBuilder = ChatRequest.builder()
                .messages(messages);
            if (tools != null && !tools.isEmpty()) {
                requestBuilder.toolSpecifications(tools);
            }

            ChatRequest request = requestBuilder.build();

            streamingModel.chat(request, new StreamingChatResponseHandler() {
                @Override
                public void onPartialResponse(String token) {
                    // Emit token immediately (true streaming, no delay)
                    fullResponse.append(token);
                    sink.next(token);
                }
                
                @Override
                public void onCompleteResponse(ChatResponse response) {
                    log.info("LLM stream complete: length={}, tokens={}", 
                        fullResponse.length(),
                        response.tokenUsage() != null ? response.tokenUsage().totalTokenCount() : "N/A");
                    if (onComplete != null) {
                        onComplete.accept(response);
                    }
                    sink.complete();
                }
                
                @Override
                public void onError(Throwable error) {
                    log.error("LLM stream error: {}", error.getMessage(), error);
                    sink.error(new RuntimeException("LLM stream failed: " + error.getMessage(), error));
                }
            });
            
        } catch (Exception e) {
            log.error("LLM stream generate failed: {}", e.getMessage(), e);
            sink.error(new RuntimeException("LLM stream failed: " + e.getMessage(), e));
        }
    }

    public reactor.core.publisher.Flux<String> streamResponse(ChatbotState state) {
        return streamResponse(state, null, null);
    }

    public reactor.core.publisher.Flux<String> streamResponse(
            ChatbotState state,
            List<ToolSpecification> tools,
            Consumer<ChatResponse> onComplete) {
        String provider = null;
        String model = null;
        if (state != null && state.getMetadata() != null) {
            Object providerValue = state.getMetadata().get(RuntimeMetadataKeys.RUNTIME_LLM_PROVIDER);
            Object modelValue = state.getMetadata().get(RuntimeMetadataKeys.RUNTIME_LLM_MODEL);
            provider = providerValue != null ? String.valueOf(providerValue) : null;
            model = modelValue != null ? String.valueOf(modelValue) : null;
        }
        final String effectiveProvider = provider;
        final String effectiveModel = model;

        return reactor.core.publisher.Flux.create(sink -> {
            streamGenerate(
                state != null ? state.getMessages() : List.of(),
                effectiveProvider,
                effectiveModel,
                tools,
                sink,
                onComplete
            );
        });
    }
    
    /**
     * Get ChatLanguageModel for non-streaming
     * 
     * @param provider LLM provider
     * @param model Model name
     * @return ChatModel instance
     */
    private ChatModel getChatModel(String provider, String model) {
        LLMConfig.ProviderConfig config = llmConfig.getProviderConfig(provider);
        String effectiveModel = model != null ? model : config.getModel();
        
        log.debug("Creating ChatModel: provider={}, model={}, baseUrl={}", 
            provider, effectiveModel, config.getBaseUrl());
        
        // All providers use OpenAI-compatible API
        return OpenAiChatModel.builder()
            .apiKey(config.getApiKey())
            .baseUrl(config.getBaseUrl())
            .modelName(effectiveModel)
            .temperature(config.getTemperature())
            .maxTokens(config.getMaxTokens())
            .timeout(config.getTimeoutDuration())
            .logRequests(true)
            .logResponses(true)
            .build();
    }
    
    /**
     * Get StreamingChatModel for streaming
     * 
     * Phase 2 Step 7.3: Create streaming model for token-by-token response
     * 
     * @param provider LLM provider
     * @param model Model name
     * @return StreamingChatModel instance
     */
    private StreamingChatModel getStreamingChatModel(String provider, String model) {
        LLMConfig.ProviderConfig config = llmConfig.getProviderConfig(provider);
        String effectiveModel = model != null ? model : config.getModel();
        
        log.debug("Creating StreamingChatModel: provider={}, model={}, baseUrl={}", 
            provider, effectiveModel, config.getBaseUrl());
        
        // All providers use OpenAI-compatible API
        return OpenAiStreamingChatModel.builder()
            .apiKey(config.getApiKey())
            .baseUrl(config.getBaseUrl())
            .modelName(effectiveModel)
            .temperature(config.getTemperature())
            .maxTokens(config.getMaxTokens())
            .timeout(config.getTimeoutDuration())
            .logRequests(true)
            .logResponses(true)
            .build();
    }
    
    /**
     * Complete a chat request (non-streaming) - Legacy method for backward compatibility
     * 
     * @param message User message
     * @return LLM response
     * @deprecated Use generate() instead
     */
    @Deprecated
    public String complete(String message) {
        log.info("LLM complete request (legacy): {}", message);
        
        return generate(List.of(UserMessage.from(message)), null, null);
    }

    /**
     * Stream complete a chat request - Legacy method for backward compatibility
     * 
     * @param message User message
     * @param callback Streaming callback
     * @deprecated Use streamGenerate() instead
     */
    @Deprecated
    public void streamComplete(String message, StreamingCallback callback) {
        log.info("LLM stream complete request (legacy): {}", message);
        
        // Create Flux and subscribe
        reactor.core.publisher.Flux.<String>create(sink ->
            streamGenerate(List.of(UserMessage.from(message)), null, null, sink)
        ).subscribe(
            token -> callback.onToken(token),
            error -> callback.onError(error),
            () -> callback.onComplete()
        );
    }
    
    /**
     * Streaming callback interface - Legacy for backward compatibility
     * @deprecated Use FluxSink<String> directly
     */
    @Deprecated
    public interface StreamingCallback {
        void onToken(String token);
        void onComplete();
        void onError(Throwable error);
    }
}
