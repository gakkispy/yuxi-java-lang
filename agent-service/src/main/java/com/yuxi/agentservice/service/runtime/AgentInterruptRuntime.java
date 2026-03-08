package com.yuxi.agentservice.service.runtime;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.checkpoint.RedisCheckpointer;
import com.yuxi.agentservice.dto.InterruptedResponse;
import com.yuxi.agentservice.state.ChatbotState;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AgentInterruptRuntime {

    public static final String METADATA_PENDING_ACTION = "pendingAction";
    public static final String METADATA_PENDING_REASON = "reason";
    public static final String METADATA_PENDING_TIMESTAMP = "timestamp";
    public static final String METADATA_REQUIRES_APPROVAL = "requiresApproval";

    private final RedisCheckpointer checkpointer;

    public InterruptedResponse getPendingInterrupt(String threadId) {
        ChatbotState state = checkpointer.loadCheckpoint(threadId, ChatbotState.class).orElse(null);
        if (state == null || !hasPendingInterrupt(state)) {
            return null;
        }
        return InterruptedResponse.builder()
            .threadId(threadId)
            .action(String.valueOf(state.getMetadata().get(METADATA_PENDING_ACTION)))
            .reason(String.valueOf(state.getMetadata().get(METADATA_PENDING_REASON)))
            .requiresApproval(true)
            .build();
    }

    public InterruptedResponse rejectInterrupted(String threadId, String feedback) {
        ChatbotState state = checkpointer.loadCheckpoint(threadId, ChatbotState.class).orElse(null);
        if (state == null || !hasPendingInterrupt(state)) {
            return null;
        }

        clearPendingInterrupt(state, threadId);
        safeSetCompleted(state, true);
        state.getMetadata().put("interrupt_rejected", true);
        if (feedback != null && !feedback.isBlank()) {
            state.getMetadata().put("interrupt_feedback", feedback);
        }
        checkpointer.saveCheckpoint(threadId, state);

        return InterruptedResponse.builder()
            .threadId(threadId)
            .action("rejected")
            .reason(feedback)
            .requiresApproval(false)
            .build();
    }

    public ResumeDirective prepareResume(String threadId, boolean approval, String feedback) {
        ChatbotState state = checkpointer.loadCheckpoint(threadId, ChatbotState.class).orElse(null);
        if (state == null || !hasPendingInterrupt(state)) {
            return ResumeDirective.notFound();
        }

        clearPendingInterrupt(state, threadId);
        if (!approval) {
            safeSetCompleted(state, true);
            state.getMetadata().put("interrupt_rejected", true);
            if (feedback != null && !feedback.isBlank()) {
                state.getMetadata().put("interrupt_feedback", feedback);
            }
            checkpointer.saveCheckpoint(threadId, state);
            return ResumeDirective.rejected();
        }

        checkpointer.saveCheckpoint(threadId, state);
        String decisionMessage = (feedback == null || feedback.isBlank())
            ? "用户已批准，请继续执行。"
            : "用户已批准，附加反馈：" + feedback;
        return ResumeDirective.approved(state.getUserId(), state.getKnowledgeBaseIds(), decisionMessage);
    }

    public ChatbotState loadState(String threadId) {
        return checkpointer.loadCheckpoint(threadId, ChatbotState.class).orElse(null);
    }

    public void saveState(String threadId, ChatbotState state) {
        checkpointer.saveCheckpoint(threadId, state);
    }

    public void markPendingInterrupt(ChatbotState state, String action, String reason) {
        if (state == null || state.getMetadata() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        state.getMetadata().put(METADATA_PENDING_ACTION, action);
        state.getMetadata().put(METADATA_PENDING_REASON, reason);
        state.getMetadata().put(METADATA_PENDING_TIMESTAMP, now);
        state.getMetadata().put(METADATA_REQUIRES_APPROVAL, true);
        checkpointer.savePendingInterrupt(state.getSessionId(), action, reason, now, 7);
    }

    public void clearPendingInterrupt(ChatbotState state, String threadId) {
        if (state != null && state.getMetadata() != null) {
            state.getMetadata().remove(METADATA_PENDING_ACTION);
            state.getMetadata().remove(METADATA_PENDING_REASON);
            state.getMetadata().remove(METADATA_PENDING_TIMESTAMP);
            state.getMetadata().remove(METADATA_REQUIRES_APPROVAL);
        }
        checkpointer.clearPendingInterrupt(threadId);
    }

    public boolean hasPendingInterrupt(ChatbotState state) {
        if (state == null || state.getMetadata() == null) {
            return false;
        }
        Object requiresApproval = state.getMetadata().get(METADATA_REQUIRES_APPROVAL);
        if (requiresApproval instanceof Boolean flag && flag) {
            return true;
        }
        return state.getMetadata().containsKey(METADATA_PENDING_ACTION);
    }

    public Map<String, Object> buildInterruptedEvent(String sessionId, ChatbotState state) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", "interrupted");
        event.put("threadId", sessionId);
        event.put("action", String.valueOf(state.getMetadata().getOrDefault(METADATA_PENDING_ACTION, "pending")));
        event.put("reason", String.valueOf(state.getMetadata().getOrDefault(METADATA_PENDING_REASON, "requires approval")));
        event.put("requiresApproval", true);
        return event;
    }

    public void safeSetCompleted(ChatbotState state, boolean completed) {
        if (state == null) {
            return;
        }
        try {
            state.setCompleted(completed);
        } catch (UnsupportedOperationException ex) {
            log.debug("State map is immutable when setting completed for session {}", state.getSessionId());
        }
    }

    public record ResumeDirective(
            ResumeStatus status,
            Long userId,
            List<String> knowledgeBaseIds,
            String decisionMessage) {

        public static ResumeDirective notFound() {
            return new ResumeDirective(ResumeStatus.NOT_FOUND, null, List.of(), null);
        }

        public static ResumeDirective rejected() {
            return new ResumeDirective(ResumeStatus.REJECTED, null, List.of(), null);
        }

        public static ResumeDirective approved(Long userId, List<String> knowledgeBaseIds, String decisionMessage) {
            return new ResumeDirective(
                ResumeStatus.APPROVED,
                userId,
                knowledgeBaseIds == null ? List.of() : knowledgeBaseIds,
                decisionMessage
            );
        }
    }

    public enum ResumeStatus {
        NOT_FOUND,
        REJECTED,
        APPROVED
    }
}
