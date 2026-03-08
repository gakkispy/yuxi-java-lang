package com.yuxi.agentservice.service.runtime;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.checkpoint.RedisCheckpointer;
import com.yuxi.agentservice.middleware.RuntimeMetadataKeys;
import com.yuxi.agentservice.service.reporter.ReporterResultAssembler;
import com.yuxi.agentservice.state.Attachment;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.model.chat.response.ChatResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrchestrationExecutionFacade {

    private final RedisCheckpointer checkpointer;
    private final ExecutionStateInitializer executionStateInitializer;

    public ChatbotState executeSync(
            SyncExecutionRequest request,
            Function<ChatbotState, ChatbotState> graphInvoker) {
        log.info("Executing chat for session: {}, user: {}", request.sessionId(), request.userId());

        long startTime = System.currentTimeMillis();
        try {
            ChatbotState state = executionStateInitializer.loadOrCreate(
                request.sessionId(),
                request.userId(),
                request.knowledgeBaseIds()
            );
            executionStateInitializer.applyRuntimeMetadata(
                state,
                request.provider(),
                request.model(),
                request.systemPrompt(),
                request.enabledTools(),
                request.enabledMcps()
            );
            executionStateInitializer.appendUserMessage(state, request.message());

            ChatbotState resultState = graphInvoker.apply(state);
            executionStateInitializer.applyCompletionStats(resultState, System.currentTimeMillis() - startTime);
            checkpointer.saveCheckpoint(request.sessionId(), resultState);
            return resultState;
        } catch (Exception e) {
            log.error("Error executing chat for session: {}", request.sessionId(), e);
            ChatbotState errorState = executionStateInitializer.createInitialState(
                request.sessionId(),
                request.userId(),
                request.knowledgeBaseIds()
            );
            errorState.setError(e.getMessage());
            return errorState;
        }
    }

    public StreamingExecutionContext initializeStreaming(StreamingExecutionRequest request) {
        log.info("Executing streaming chat for session: {}, user: {}", request.sessionId(), request.userId());

        long startTime = System.currentTimeMillis();
        ChatbotState state = executionStateInitializer.loadOrCreate(
            request.sessionId(),
            request.userId(),
            request.knowledgeBaseIds()
        );
        executionStateInitializer.applyRuntimeMetadata(
            state,
            request.provider(),
            request.model(),
            request.systemPrompt(),
            request.enabledTools(),
            request.enabledMcps()
        );
        if (request.agentId() != null && !request.agentId().isBlank()) {
            state.getMetadata().put("agent_graph", request.agentId());
        }
        if (request.initialMetadata() != null && !request.initialMetadata().isEmpty()) {
            state.getMetadata().putAll(request.initialMetadata());
        }
        executionStateInitializer.prepareStreamingAttachments(state, request.attachments());
        executionStateInitializer.appendUserMessage(state, request.message());
        return new StreamingExecutionContext(state, startTime);
    }

    public void saveInterruptedStreamingState(String sessionId, ChatbotState state) {
        checkpointer.saveCheckpoint(sessionId, state);
    }

    public Map<String, Object> buildDoneEvent(String sessionId, long elapsed, ChatResponse lastResponse) {
        return buildDoneEvent(sessionId, elapsed, lastResponse, null);
    }

    public Map<String, Object> buildDoneEvent(String sessionId, long elapsed, ChatResponse lastResponse, ChatbotState state) {
        Map<String, Object> doneEvent = new HashMap<>();
        doneEvent.put("type", "done");
        doneEvent.put("sessionId", sessionId);
        doneEvent.put("timeMs", elapsed);
        if (lastResponse != null && lastResponse.tokenUsage() != null) {
            Map<String, Object> usage = new HashMap<>();
            usage.put("input", lastResponse.tokenUsage().inputTokenCount());
            usage.put("output", lastResponse.tokenUsage().outputTokenCount());
            usage.put("total", lastResponse.tokenUsage().totalTokenCount());
            doneEvent.put("usage", usage);
        }
        appendReporterDoneMetadata(doneEvent, state);
        return doneEvent;
    }

    private void appendReporterDoneMetadata(Map<String, Object> doneEvent, ChatbotState state) {
        if (!isReporterState(state)) {
            return;
        }

        List<String> requestedMcps = extractRequestedMcps(state);
        ReporterResultAssembler.ReporterSummary summary = ReporterResultAssembler.summarize(state, requestedMcps);
        ReporterResultAssembler.applyToState(state, summary, false);
        doneEvent.put("metadata", ReporterResultAssembler.toMetadataMap(summary));
    }

    private boolean isReporterState(ChatbotState state) {
        if (state == null || state.getMetadata() == null) {
            return false;
        }
        Object agentGraph = state.getMetadata().get("agent_graph");
        return "reporter".equals(String.valueOf(agentGraph));
    }

    private List<String> extractRequestedMcps(ChatbotState state) {
        if (state == null || state.getMetadata() == null) {
            return List.of();
        }
        List<String> runtimeMcps = toStringList(state.getMetadata().get(RuntimeMetadataKeys.RUNTIME_ENABLED_MCPS));
        if (!runtimeMcps.isEmpty()) {
            return runtimeMcps;
        }
        List<String> configuredMcps = toStringList(state.getMetadata().get(RuntimeMetadataKeys.ENABLED_MCPS));
        if (!configuredMcps.isEmpty()) {
            return configuredMcps;
        }
        return List.of();
    }

    private List<String> toStringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<String> normalized = new java.util.ArrayList<>();
        for (Object item : list) {
            if (item != null) {
                normalized.add(String.valueOf(item));
            }
        }
        return normalized;
    }

    public void completeStreaming(String sessionId, ChatbotState state, long elapsed) {
        executionStateInitializer.applyCompletionStats(state, elapsed);
        try {
            checkpointer.saveCheckpoint(sessionId, state);
        } catch (Exception checkpointError) {
            log.warn("Failed to save checkpoint for streaming session {}: {}", sessionId, checkpointError.getMessage());
        }
    }

    public Map<String, Object> buildUnexpectedErrorEvent(String errorMessage) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("type", "error");
        payload.put("error_type", "unexpected_error");
        payload.put("error_message", errorMessage != null ? errorMessage : "unknown_error");
        return payload;
    }

    public ServerSentEvent<Map<String, Object>> toSse(Map<String, Object> payload) {
        return ServerSentEvent.<Map<String, Object>>builder()
            .event("message")
            .data(payload)
            .build();
    }

    public record SyncExecutionRequest(
            String sessionId,
            Long userId,
            String message,
            List<String> knowledgeBaseIds,
            String provider,
            String model,
            String systemPrompt,
            List<String> enabledTools,
            List<String> enabledMcps) {
    }

    public record StreamingExecutionRequest(
            String sessionId,
            Long userId,
            String message,
            List<String> knowledgeBaseIds,
            String provider,
            String model,
            String systemPrompt,
            List<String> enabledTools,
            List<String> enabledMcps,
            String agentId,
                Map<String, Object> initialMetadata,
            List<Attachment> attachments) {
    }

    public record StreamingExecutionContext(ChatbotState state, long startTimeMillis) {
    }
}
