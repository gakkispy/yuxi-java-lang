package com.yuxi.agentservice.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.PostConstruct;

import org.bsc.langgraph4j.CompiledGraph;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;

import com.yuxi.agentservice.checkpoint.RedisCheckpointer;
import com.yuxi.agentservice.dto.InterruptedResponse;
import com.yuxi.agentservice.service.runtime.AgentInterruptRuntime;
import com.yuxi.agentservice.service.runtime.OrchestrationExecutionFacade;
import com.yuxi.agentservice.service.runtime.graph.GraphAssemblyFactory;
import com.yuxi.agentservice.service.runtime.node.AgentNodeHandler;
import com.yuxi.agentservice.service.runtime.node.PrepareNodeHandler;
import com.yuxi.agentservice.service.runtime.node.ToolNodeHandler;
import com.yuxi.agentservice.service.runtime.stream.StreamingRoundCoordinator;
import com.yuxi.agentservice.state.Attachment;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.model.chat.response.ChatResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

/**
 * Agent Orchestrator Service - Core orchestration logic using LangGraph4j
 * 
 * Based on agent-service-rebuild-plan.md Week 7-9 deliverables
 * Implements LangGraph4j StateGraph for agent workflow
 * 
 * Phase 2 Step 7.1 + Step 9 Implementation:
 * - prepareNode: RAG retrieval with Milvus (Step 9)
 * - agentNode: LLM inference with LangChain4j (Step 8)
 * - toolNode: Tool execution (Step 10)
 * - Streaming SSE support
 * 
 * @see docs/vibe/phase2-step7-langgraph4j-implementation.md
 * @see docs/vibe/phase2-step8-llm-service-implementation.md
 * @see docs/vibe/phase2-step9-rag-service-implementation.md
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentOrchestratorService {
    
    private final RedisCheckpointer checkpointer;
    private final OrchestrationExecutionFacade executionFacade;
    private final StreamingRoundCoordinator streamingRoundCoordinator;
    private final AgentInterruptRuntime agentInterruptRuntime;
    private final GraphAssemblyFactory graphAssemblyFactory;
    private final PrepareNodeHandler prepareNodeHandler;
    private final AgentNodeHandler agentNodeHandler;
    private final ToolNodeHandler toolNodeHandler;
    
    private CompiledGraph<ChatbotState> graph;
    
    /**
     * Initialize LangGraph4j StateGraph
     * 
     * Phase 2 Step 7.2: StateGraph Integration
     * Creates the agent workflow state machine with nodes and conditional edges
     */
    @PostConstruct
    public void initGraph() {
        try {
            log.info("Initializing LangGraph4j StateGraph for Agent Orchestration");

            this.graph = graphAssemblyFactory.compileChatbotGraph(
                this::prepareNodeAction,
                this::agentNodeAction,
                this::toolNodeAction,
                this::shouldContinue
            );
            
            log.info("LangGraph4j StateGraph initialized successfully");
            
        } catch (Exception e) {
            log.error("Failed to initialize StateGraph", e);
            throw new RuntimeException("StateGraph initialization failed", e);
        }
    }
    
    /**
     * Execute agent workflow for a single message 
     * 
     * Phase 2 Step 7.2: Uses LangGraph4j StateGraph.invoke() for orchestration
     * 
     * @param sessionId Session identifier
     * @param userId User identifier
     * @param message User message
     * @param knowledgeBaseIds Knowledge base IDs for RAG
     * @return Updated state
     */
    public ChatbotState executeChat(String sessionId, Long userId, String message, List<String> knowledgeBaseIds) {
        return executeChat(sessionId, userId, message, knowledgeBaseIds, null, null);
        }

        public ChatbotState executeChat(
            String sessionId,
            Long userId,
            String message,
            List<String> knowledgeBaseIds,
            String provider,
            String model) {
        return executeChat(sessionId, userId, message, knowledgeBaseIds, provider, model, null, null, null);
    }

    public ChatbotState executeChat(
            String sessionId,
            Long userId,
            String message,
            List<String> knowledgeBaseIds,
            String provider,
            String model,
            String systemPrompt,
            List<String> enabledTools,
            List<String> enabledMcps) {
        OrchestrationExecutionFacade.SyncExecutionRequest request = new OrchestrationExecutionFacade.SyncExecutionRequest(
            sessionId,
            userId,
            message,
            knowledgeBaseIds,
            provider,
            model,
            systemPrompt,
            enabledTools,
            enabledMcps
        );
        return executionFacade.executeSync(request, state -> graph.invoke(state.data()).orElse(state));
    }
    
    /**
     * Execute agent workflow with streaming
     * 
     * Phase 2 Step 7.2: Uses LangGraph4j StateGraph.stream() for streaming orchestration
     */
    public Flux<ServerSentEvent<Map<String, Object>>> executeStreamingChat(
            String sessionId, Long userId, String message, List<String> knowledgeBaseIds) {
        return executeStreamingChat(sessionId, userId, message, knowledgeBaseIds, null, null, null, null, null, null, null, null);
        }

        public Flux<ServerSentEvent<Map<String, Object>>> executeStreamingChat(
            String sessionId,
            Long userId,
            String message,
            List<String> knowledgeBaseIds,
            String provider,
            String model) {
            return executeStreamingChat(sessionId, userId, message, knowledgeBaseIds, provider, model, null, null, null, null, null, null);
            }

            public Flux<ServerSentEvent<Map<String, Object>>> executeStreamingChat(
                String sessionId,
                Long userId,
                String message,
                List<String> knowledgeBaseIds,
                String provider,
                String model,
                List<Attachment> attachments) {

                return executeStreamingChat(
                    sessionId,
                    userId,
                    message,
                    knowledgeBaseIds,
                    provider,
                    model,
                    null,
                    null,
                    null,
                    null,
                    null,
                    attachments
                );
            }

            public Flux<ServerSentEvent<Map<String, Object>>> executeStreamingChat(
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

        OrchestrationExecutionFacade.StreamingExecutionRequest request =
            new OrchestrationExecutionFacade.StreamingExecutionRequest(
                sessionId,
                userId,
                message,
                knowledgeBaseIds,
                provider,
                model,
                systemPrompt,
                enabledTools,
                enabledMcps,
                agentId,
                initialMetadata,
                attachments
            );

        return Flux.create(sink -> {
            try {
                OrchestrationExecutionFacade.StreamingExecutionContext context = executionFacade.initializeStreaming(request);
                ChatbotState state = context.state();
                final ChatbotState[] lastState = new ChatbotState[] { state };
                
                // 1. Emit init event
                sink.next(executionFacade.toSse(Map.of(
                    "type", "init",
                    "content", message,
                    "sessionId", sessionId
                )));

                state = prepareNode(state);
                lastState[0] = state;

                Object ragResultCount = state.getMetadata().get("rag_results_count");
                if (ragResultCount instanceof Number count && count.intValue() > 0) {
                    Map<String, Object> sourceEvent = new HashMap<>();
                    sourceEvent.put("type", "source_citation");
                    sourceEvent.put("sessionId", sessionId);
                    sourceEvent.put("ragResults", count.intValue());
                    Object contextLength = state.getMetadata().get("rag_context_length");
                    if (contextLength instanceof Number len) {
                        sourceEvent.put("contextLength", len.intValue());
                    }
                    sink.next(executionFacade.toSse(sourceEvent));
                }

                StreamingRoundCoordinator.StreamingRoundResult roundResult = streamingRoundCoordinator.runRounds(
                    state,
                    sessionId,
                    6,
                    payload -> sink.next(executionFacade.toSse(payload))
                );
                ChatResponse lastResponse = roundResult.lastResponse();
                lastState[0] = state;

                if (roundResult.interrupted()) {
                    executionFacade.saveInterruptedStreamingState(sessionId, state);
                    sink.complete();
                    return;
                }
                
                // 3. Emit finished event
                long elapsed = System.currentTimeMillis() - context.startTimeMillis();
                sink.next(executionFacade.toSse(executionFacade.buildDoneEvent(sessionId, elapsed, lastResponse, lastState[0])));
                
                executionFacade.completeStreaming(sessionId, lastState[0], elapsed);
                sink.complete();
                
            } catch (Exception e) {
                log.error("Error in streaming chat", e);
                sink.next(executionFacade.toSse(executionFacade.buildUnexpectedErrorEvent(e.getMessage())));
                sink.complete();
            }
        });
    }

    public Flux<ServerSentEvent<Map<String, Object>>> executeStreamingChat(
            String sessionId,
            Long userId,
            String message,
            List<String> knowledgeBaseIds,
            String provider,
            String model,
            String systemPrompt,
            List<String> enabledTools,
            List<String> enabledMcps,
            List<Attachment> attachments) {
        return executeStreamingChat(
            sessionId,
            userId,
            message,
            knowledgeBaseIds,
            provider,
            model,
            systemPrompt,
            enabledTools,
            enabledMcps,
            null,
            null,
            attachments
        );
    }

    public Flux<ServerSentEvent<Map<String, Object>>> executeStreamingChat(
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
            List<Attachment> attachments) {
        return executeStreamingChat(
            sessionId,
            userId,
            message,
            knowledgeBaseIds,
            provider,
            model,
            systemPrompt,
            enabledTools,
            enabledMcps,
            agentId,
            null,
            attachments
        );
    }
    
    /**
     * Get conversation history
     */
    public ChatbotState getHistory(String sessionId) {
        return checkpointer.loadCheckpoint(sessionId, ChatbotState.class)
            .orElse(null);
    }
    
    /**
     * Clear conversation history
     */
    public void clearHistory(String sessionId) {
        checkpointer.deleteCheckpoint(sessionId);
        log.info("Cleared history for session: {}", sessionId);
    }
    
    // ==================== Node Functions ====================
    
    /**
     * prepareNode - Prepare context with RAG retrieval
     * 
     * Phase 2 Step 9: Implements RAG retrieval with Milvus
     * 
     * @param state Current state
     * @return Updated state with context
     */
    private ChatbotState prepareNode(ChatbotState state) {
        return prepareNodeHandler.handle(state);
    }
    
    /**
     * agentNode - LLM inference with tool binding
     * 
     * Phase 2 Step 7.1: Implements LLM call with tool detection
     * Note: Will be upgraded to use LangChain4j ToolSpecification in Step 8
     * 
     * @param state Current state
     * @return Updated state with LLM response
     */
    /**
     * agentNode - LLM inference with tool support
     * 
     * Phase 2 Step 7.4: Tool-enhanced agent node with automatic tool discovery
     * Uses LangChain4j @Tool annotations and ToolSpecifications
     * 
     * @param state Current state
     * @return Updated state with LLM response and potential tool calls
     */
    private ChatbotState agentNode(ChatbotState state) {
        return agentNodeHandler.handle(state);
    }
    
    /**
     * toolNode - Execute tools
     * 
     * Phase 2 Step 7.1: Implements tool execution logic
     * Note: Will be integrated with @Tool annotations in Step 10
     * 
     * @param state Current state
     * @return Updated state with tool results
     */
    private ChatbotState toolNode(ChatbotState state) {
        return toolNodeHandler.handle(state);
    }

    private Map<String, Object> prepareNodeAction(ChatbotState state) {
        return prepareNode(state).data();
    }

    private Map<String, Object> agentNodeAction(ChatbotState state) {
        return agentNode(state).data();
    }

    private Map<String, Object> toolNodeAction(ChatbotState state) {
        return toolNode(state).data();
    }
    
    // ==================== Helper Methods ====================
    
    /**
     * Execute tool by name
     * 
     * Phase 2 Step 10: Integrated with @Tool annotated methods
     */
    /**
     * Conditional routing function for StateGraph
     * 
     * Phase 2 Step 7.2: Determines whether to continue to tools or end
     * 
     * @param state Current state
     * @return "continue" if tools needed, "end" otherwise
     */
    private String shouldContinue(ChatbotState state) {
        // Check if LLM requested tool calls
        if ("tools".equals(state.getNextAction())) {
            log.debug("Routing to tools node (tool calls detected)");
            return "continue";
        }
        
        // Check if error occurred
        if (state.getError() != null) {
            log.warn("Routing to end (error occurred: {})", state.getError());
            return "end";
        }
        
        // Default: end workflow
        log.debug("Routing to end (no tool calls)");
        return "end";
    }
    
    public InterruptedResponse getPendingInterrupt(String threadId) {
        return agentInterruptRuntime.getPendingInterrupt(threadId);
    }

    public Flux<ServerSentEvent<Map<String, Object>>> resumeInterrupted(
            String threadId,
            boolean approval,
            String feedback) {
        AgentInterruptRuntime.ResumeDirective directive = agentInterruptRuntime.prepareResume(
            threadId,
            approval,
            feedback
        );

        if (directive.status() == AgentInterruptRuntime.ResumeStatus.NOT_FOUND) {
            return Flux.just(executionFacade.toSse(Map.of(
                "type", "error",
                "error_type", "interrupt_not_found",
                "error_message", "No pending interrupt for thread " + threadId
            )));
        }

        if (directive.status() == AgentInterruptRuntime.ResumeStatus.REJECTED) {
            return Flux.just(executionFacade.toSse(Map.of(
                "type", "done",
                "sessionId", threadId,
                "rejected", true,
                "content", "User rejected pending action"
            )));
        }

        return executeStreamingChat(
            threadId,
            directive.userId(),
            directive.decisionMessage(),
            directive.knowledgeBaseIds()
        );
    }

    public InterruptedResponse rejectInterrupted(String threadId, String feedback) {
        return agentInterruptRuntime.rejectInterrupted(threadId, feedback);
    }
    
}
