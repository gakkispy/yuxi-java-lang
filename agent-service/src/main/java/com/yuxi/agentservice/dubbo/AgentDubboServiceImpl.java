/*
 * @Date: 2026-02-12 10:33:29
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-27 17:33:30
 * @FilePath: /yuxi-java-lang/agent-service/src/main/java/com/yuxi/agentservice/dubbo/AgentDubboServiceImpl.java
 */
package com.yuxi.agentservice.dubbo;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import org.apache.dubbo.config.annotation.DubboService;
import org.apache.dubbo.rpc.RpcContext;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.agentservice.agent.AgentExecutionRequest;
import com.yuxi.agentservice.agent.IAgent;
import com.yuxi.agentservice.config.LLMConfig;
import com.yuxi.agentservice.registry.AgentRegistry;
import com.yuxi.agentservice.registry.ToolRegistry;
import com.yuxi.agentservice.service.AgentOrchestratorService;
import com.yuxi.agentservice.state.Attachment;
import com.yuxi.agentservice.state.ChatbotState;
import com.yuxi.api.agent.AgentService;
import com.yuxi.api.agent.dto.AgentInfo;
import com.yuxi.api.agent.dto.AgentMessage;
import com.yuxi.api.agent.dto.CheckProviderRequest;
import com.yuxi.api.agent.dto.CheckProviderResponse;
import com.yuxi.api.agent.dto.CompleteRequest;
import com.yuxi.api.agent.dto.CompleteResponse;
import com.yuxi.api.agent.dto.CompleteWithRAGRequest;
import com.yuxi.api.agent.dto.ExecuteAgentRequest;
import com.yuxi.api.agent.dto.ExecuteAgentResponse;
import com.yuxi.api.agent.dto.ExecuteAgentSyncRequest;
import com.yuxi.api.agent.dto.ExecuteAgentSyncResponse;
import com.yuxi.api.agent.dto.ExecuteToolRequest;
import com.yuxi.api.agent.dto.ExecuteToolResponse;
import com.yuxi.api.agent.dto.GetAgentInfoRequest;
import com.yuxi.api.agent.dto.GetAgentInfoResponse;
import com.yuxi.api.agent.dto.LLMMessage;
import com.yuxi.api.agent.dto.ListAgentsRequest;
import com.yuxi.api.agent.dto.ListAgentsResponse;
import com.yuxi.api.agent.dto.ListProvidersRequest;
import com.yuxi.api.agent.dto.ListProvidersResponse;
import com.yuxi.api.agent.dto.ListToolsRequest;
import com.yuxi.api.agent.dto.ListToolsResponse;
import com.yuxi.api.agent.dto.StreamCompleteRequest;
import com.yuxi.api.agent.dto.StreamCompleteResponse;
import com.yuxi.api.agent.dto.StreamCompleteWithRAGRequest;
import com.yuxi.api.agent.dto.ToolInfo;
import com.yuxi.api.common.Status;
import com.yuxi.common.exception.ErrorCode;

import dev.langchain4j.data.message.AiMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Agent Dubbo Service Implementation
 * 
 * Implements AgentService interface for Dubbo RPC
 * Based on agent-service-rebuild-plan.md Week 7-9 deliverables
 */
@Slf4j
@DubboService(version = "1.0.0", group = "yuxi-know", timeout = 120000)
@Component
@RequiredArgsConstructor
public class AgentDubboServiceImpl implements AgentService {
    
    private final AgentOrchestratorService orchestratorService;
    private final AgentRegistry agentRegistry;
    private final ToolRegistry toolRegistry;
    private final LLMConfig llmConfig;
    private final ObjectMapper objectMapper;
    private final ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();
    private final HttpClient healthCheckClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();
    
    /**
     * 获取当前请求的用户 ID
     * 逻辑：优先从 Dubbo 附件读取，取不到则视为系统/匿名用户 (0L)
     */
    private Long getCurrentUserId() {
        String userIdAttachment = RpcContext.getServerAttachment().getAttachment("x-user-id");
        if (userIdAttachment == null || userIdAttachment.isBlank()) {
            log.warn("No userId found in Dubbo attachments, using default 0L");
            return 0L;
        }

        try {
            return Long.parseLong(userIdAttachment);
        } catch (NumberFormatException e) {
            log.warn("Invalid userId '{}' in Dubbo attachments, using default 0L", userIdAttachment);
            return 0L;
        }
    }
    
    @Override
    public CompleteResponse complete(CompleteRequest request) {
        try {
            log.info("Dubbo complete request - provider: {}, messages: {}", 
                request.getProvider(), request.getMessages().size());
            
            // Extract user message
            String userMessage = extractLastUserMessage(request.getMessages());
            if (userMessage == null) {
                return CompleteResponse.builder()
                    .status(Status.error(ErrorCode.MESSAGE_NOT_FOUND))
                    .build();
            }
            
            // Generate session ID
            String sessionId = UUID.randomUUID().toString();
            
            // Execute chat
            ChatbotState state = orchestratorService.executeChat(
                sessionId, 
                getCurrentUserId(),
                userMessage, 
                new ArrayList<>()
            );
            
            // Extract assistant response
            String response = extractLastAssistantMessage(state);
            
            return CompleteResponse.builder()
                .status(Status.success())
                .content(response)
                .model(request.getProvider())
                .promptTokens(0) // TODO: Calculate actual tokens
                .completionTokens(0)
                .totalTokens(0)
                .build();
                
        } catch (Exception e) {
            log.error("Error in complete", e);
            return CompleteResponse.builder()
                .status(Status.error(e.getMessage()))
                .build();
        }
    }
    
    @Override
    public CompleteResponse completeWithRAG(CompleteWithRAGRequest request) {
        try {
            log.info("Dubbo completeWithRAG request - knowledgeBaseIds: {}", 
                request.getKnowledgeBaseIds());
            
            // Extract user message
            String userMessage = extractLastUserMessage(request.getMessages());
            if (userMessage == null) {
                return CompleteResponse.builder()
                    .status(Status.error(ErrorCode.MESSAGE_NOT_FOUND))
                    .build();
            }
            
            // Generate session ID
            String sessionId = UUID.randomUUID().toString();
            
            // Execute chat with RAG
            ChatbotState state = orchestratorService.executeChat(
                sessionId,
                getCurrentUserId(),
                userMessage,
                request.getKnowledgeBaseIds()
            );
            
            // Extract assistant response
            String response = extractLastAssistantMessage(state);
            
            return CompleteResponse.builder()
                .status(Status.success())
                .content(response)
                .model(request.getProvider())
                .promptTokens(0)
                .completionTokens(0)
                .totalTokens(0)
                .build();
                
        } catch (Exception e) {
            log.error("Error in completeWithRAG", e);
            return CompleteResponse.builder()
                .status(Status.error(e.getMessage()))
                .build();
        }
    }
    
    @Override
    public CompletableFuture<StreamCompleteResponse> streamComplete(StreamCompleteRequest request) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.info("Dubbo streamComplete request");

                String userMessage = extractLastUserMessage(request.getMessages());
                if (userMessage == null || userMessage.isBlank()) {
                    return StreamCompleteResponse.builder()
                        .status(Status.error(ErrorCode.MESSAGE_NOT_FOUND))
                        .build();
                }
                String sessionId = UUID.randomUUID().toString();

                List<String> chunks = orchestratorService.executeStreamingChat(
                        sessionId,
                        getCurrentUserId(),
                        userMessage,
                    new ArrayList<>(),
                    request.getProvider(),
                    null)
                    .map(event -> {
                        try {
                            return objectMapper.writeValueAsString(event.data());
                        } catch (Exception e) {
                            log.warn("Serialize stream event failed", e);
                            return "{\"type\":\"error\",\"error_message\":\"serialize_failed\"}";
                        }
                    })
                    .collectList()
                    .blockOptional(Duration.ofSeconds(120))
                    .orElseGet(ArrayList::new);
                
                return StreamCompleteResponse.builder()
                    .status(Status.success())
                    .sessionId(sessionId)
                    .chunks(chunks)
                    .done(true)
                    .build();
                    
            } catch (Exception e) {
                log.error("Error in streamComplete", e);
                return StreamCompleteResponse.builder()
                    .status(Status.error(ErrorCode.INTERNAL_ERROR))
                    .build();
            }
        }, executorService);
    }
    
    @Override
    public CompletableFuture<StreamCompleteResponse> streamCompleteWithRAG(StreamCompleteWithRAGRequest request) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                log.info("Dubbo streamCompleteWithRAG request - agentId: {}", request.getAgentId());
                
                String userMessage = extractLastUserMessage(request.getMessages());
                if (userMessage == null || userMessage.isBlank()) {
                    return StreamCompleteResponse.builder()
                        .status(Status.error(ErrorCode.MESSAGE_NOT_FOUND))
                        .build();
                }
                String sessionId = firstNonBlank(request.getSessionId(), UUID.randomUUID().toString());
                Long userId = getCurrentUserId();

                IAgent agent = resolveAgent(request.getAgentId());
                if (agent == null) {
                    return StreamCompleteResponse.builder()
                        .status(Status.notFound("Agent not found: " + request.getAgentId()))
                        .build();
                }

                AgentExecutionRequest executionRequest = AgentExecutionRequest.builder()
                    .sessionId(sessionId)
                    .userId(userId)
                    .message(userMessage)
                    .knowledgeBaseIds(request.getKnowledgeBaseIds())
                    .provider(request.getProvider())
                    .model(request.getModel())
                    .attachments(toStateAttachments(request.getAttachments()))
                    .build();

                List<String> chunks = agent.stream(executionRequest)
                    .map(event -> {
                        try {
                            return objectMapper.writeValueAsString(event.data());
                        } catch (Exception e) {
                            log.warn("Serialize stream event failed", e);
                            return "{\"type\":\"error\",\"error_message\":\"serialize_failed\"}";
                        }
                    })
                    .collectList()
                    .blockOptional(Duration.ofSeconds(120))
                    .orElseGet(ArrayList::new);
                
                return StreamCompleteResponse.builder()
                    .status(Status.success())
                    .sessionId(sessionId)
                    .chunks(chunks)
                    .done(true)
                    .build();
                    
            } catch (Exception e) {
                log.error("Error in streamCompleteWithRAG", e);
                return StreamCompleteResponse.builder()
                    .status(Status.error(e.getMessage()))
                    .build();
            }
        }, executorService);
    }
    
    @Override
    public ExecuteAgentResponse executeAgent(ExecuteAgentRequest request) {
        try {
            log.info("Dubbo executeAgent request - agentType: {}, sessionId: {}", 
                request.getAgentId(), request.getSessionId());

            String sessionId = request.getSessionId() != null && !request.getSessionId().isBlank()
                ? request.getSessionId()
                : UUID.randomUUID().toString();

            IAgent agent = resolveAgent(request.getAgentId());
            if (agent == null) {
                return ExecuteAgentResponse.builder()
                    .status(Status.notFound("Agent not found: " + request.getAgentId()))
                    .build();
            }
            
            ChatbotState state = agent.execute(AgentExecutionRequest.builder()
                .sessionId(sessionId)
                .userId(getCurrentUserId())
                .message(request.getMessage())
                .knowledgeBaseIds(request.getKnowledgeBaseIds())
                .model(request.getModel())
                .systemPrompt(request.getSystemPrompt())
                .build());
            
            // Convert LangChain4j ChatMessage list to API AgentMessage DTOs
            List<AgentMessage> messages = state.getMessages().stream()
                .map(m -> switch (m) {
                    case dev.langchain4j.data.message.UserMessage um ->
                        AgentMessage.builder().role("user").content(um.singleText()).build();
                    case dev.langchain4j.data.message.AiMessage am ->
                        AgentMessage.builder().role("assistant").content(am.text()).build();
                    case dev.langchain4j.data.message.SystemMessage sm ->
                        AgentMessage.builder().role("system").content(sm.text()).build();
                    case dev.langchain4j.data.message.ToolExecutionResultMessage tr ->
                        AgentMessage.builder().role("tool").content(tr.text()).build();
                    default ->
                        AgentMessage.builder().role("unknown").content(m.toString()).build();
                })
                .collect(Collectors.toList());
            
            return ExecuteAgentResponse.builder()
                .status(Status.success())
                .sessionId(sessionId)
                .messages(messages)
                .done(state.getCompleted())
                .build();
                
        } catch (Exception e) {
            log.error("Error in executeAgent", e);
            return ExecuteAgentResponse.builder()
                .status(Status.error(e.getMessage()))
                .build();
        }
    }
    
    @Override
    public ExecuteAgentSyncResponse executeAgentSync(ExecuteAgentSyncRequest request) {
        try {
            log.info("Dubbo executeAgentSync request - agentType: {}", request.getAgentId());
            String sessionId = request.getSessionId() != null && !request.getSessionId().isBlank()
                ? request.getSessionId()
                : UUID.randomUUID().toString();
            Long userId = request.getUserId() != null ? request.getUserId().longValue() : getCurrentUserId();
            String model = firstNonBlank(request.getModel(), request.getModelName());

            IAgent agent = resolveAgent(request.getAgentId());
            if (agent == null) {
                return ExecuteAgentSyncResponse.builder()
                    .status(Status.notFound("Agent not found: " + request.getAgentId()))
                    .build();
            }
            
            ChatbotState state = agent.execute(AgentExecutionRequest.builder()
                .sessionId(sessionId)
                .userId(userId)
                .message(request.getMessage())
                .knowledgeBaseIds(request.getKnowledgeBaseIds())
                .provider(request.getProvider())
                .model(model)
                .systemPrompt(request.getSystemPrompt())
                .enabledTools(request.getTools())
                .enabledMcps(request.getMcps())
                .build());
            
            String response = extractLastAssistantMessage(state);
            
            return ExecuteAgentSyncResponse.builder()
                .status(Status.success())
                .message(response)
                .build();
                
        } catch (Exception e) {
            log.error("Error in executeAgentSync", e);
            return ExecuteAgentSyncResponse.builder()
                .status(Status.error(e.getMessage()))
                .build();
        }
    }
    
    @Override
    public ListAgentsResponse listAgents(ListAgentsRequest request) {
        log.info("Dubbo listAgents request");
        List<AgentInfo> agents = agentRegistry.listAgentInfos();
        
        return ListAgentsResponse.builder()
            .status(Status.success())
            .agents(agents)
            .build();
    }
    
    @Override
    public GetAgentInfoResponse getAgentInfo(GetAgentInfoRequest request) {
        log.info("Dubbo getAgentInfo request - agentId: {}", request.getAgentId());

        AgentInfo info = agentRegistry.getAgentInfo(request.getAgentId()).orElse(null);
        if (info == null) {
            return GetAgentInfoResponse.builder()
                .status(Status.notFound("Agent not found: " + request.getAgentId()))
                .build();
        }
        
        return GetAgentInfoResponse.builder()
            .status(Status.success())
            .agent(info)
            .build();
    }
    
    @Override
    public ListToolsResponse listTools(ListToolsRequest request) {
        log.info("Dubbo listTools request");

        List<ToolInfo> tools = toolRegistry.getAllTools().stream()
            .map(tool -> ToolInfo.builder()
                .id((String) tool.getOrDefault("id", tool.getOrDefault("name", "unknown")))
                .name((String) tool.getOrDefault("name", "unknown"))
                .description((String) tool.getOrDefault("description", ""))
                .parametersSchema(String.valueOf(tool.getOrDefault("parameters", "{}")))
                .available(true)
                .build())
            .collect(Collectors.toList());
        
        return ListToolsResponse.builder()
            .status(Status.success())
            .tools(tools)
            .build();
    }
    
    @Override
    public ExecuteToolResponse executeTool(ExecuteToolRequest request) {
        try {
            log.info("Dubbo executeTool request - toolName: {}", request.getToolName());

            var args = request.getArguments() != null ? new java.util.HashMap<String, Object>(request.getArguments())
                : new java.util.HashMap<String, Object>();
            var result = toolRegistry.executeTool(request.getToolName(), args);
            boolean success = Boolean.TRUE.equals(result.get("success"));

            return ExecuteToolResponse.builder()
                .status(success ? Status.success() : Status.error(500, (String) result.getOrDefault("error", "Tool execution failed")))
                .result(String.valueOf(result.getOrDefault("output", result)))
                .success(success)
                .error((String) result.get("error"))
                .build();
                
        } catch (Exception e) {
            log.error("Error in executeTool", e);
            return ExecuteToolResponse.builder()
                .status(Status.error(e.getMessage()))
                .success(false)
                .error(e.getMessage())
                .build();
        }
    }
    
    @Override
    public CheckProviderResponse checkProvider(CheckProviderRequest request) {
        log.info("Dubbo checkProvider request - provider: {}", request.getProvider());

        try {
            LLMConfig.ProviderConfig providerConfig = llmConfig.getProviderConfig(request.getProvider());
            if (providerConfig.getApiKey() == null || providerConfig.getApiKey().isBlank()) {
                return CheckProviderResponse.builder()
                    .status(Status.error(400, "Provider apiKey is empty"))
                    .available(false)
                    .provider(request.getProvider())
                    .build();
            }

            if (providerConfig.getBaseUrl() == null || providerConfig.getBaseUrl().isBlank()) {
                return CheckProviderResponse.builder()
                    .status(Status.error(400, "Provider baseUrl is empty"))
                    .available(false)
                    .provider(request.getProvider())
                    .build();
            }

            String baseUrl = providerConfig.getBaseUrl().endsWith("/")
                ? providerConfig.getBaseUrl()
                : providerConfig.getBaseUrl() + "/";
            ProbeResult modelsProbe = probeModels(baseUrl, providerConfig.getApiKey());
            if (modelsProbe.ok()) {
                return CheckProviderResponse.builder()
                    .status(Status.success("Provider is available (/models)"))
                    .available(true)
                    .provider(request.getProvider())
                    .build();
            }

            ProbeResult chatProbe = probeChatCompletions(
                baseUrl,
                providerConfig.getApiKey(),
                providerConfig.getModel()
            );
            if (chatProbe.ok()) {
                return CheckProviderResponse.builder()
                    .status(Status.success("Provider is available (/chat/completions fallback)"))
                    .available(true)
                    .provider(request.getProvider())
                    .build();
            }

            int code = chatProbe.statusCode() > 0
                ? chatProbe.statusCode()
                : (modelsProbe.statusCode() > 0 ? modelsProbe.statusCode() : 500);
            String message = String.format(
                "Provider health check failed. /models: %s; /chat/completions: %s",
                modelsProbe.message(),
                chatProbe.message()
            );

            return CheckProviderResponse.builder()
                .status(Status.error(code, message))
                .available(false)
                .provider(request.getProvider())
                .build();
        } catch (Exception e) {
            return CheckProviderResponse.builder()
                .status(Status.error(400, "Provider check failed: " + e.getMessage()))
                .available(false)
                .provider(request.getProvider())
                .build();
        }
    }
    
    @Override
    public ListProvidersResponse listProviders(ListProvidersRequest request) {
        log.info("Dubbo listProviders request");

        LinkedHashSet<String> providerSet = new LinkedHashSet<>();

        // 1) Providers declared in llm.providers map (if any)
        if (llmConfig.getProviders() != null) {
            providerSet.addAll(llmConfig.getProviders().keySet());
        }

        // 2) Built-in provider sections in LLMConfig
        if (llmConfig.getOpenai() != null) {
            providerSet.add("openai");
        }
        if (llmConfig.getSiliconflow() != null) {
            providerSet.add("siliconflow");
        }
        if (llmConfig.getDeepseek() != null) {
            providerSet.add("deepseek");
        }

        List<String> providers = new ArrayList<>(providerSet);
        
        return ListProvidersResponse.builder()
            .status(Status.success())
            .providers(providers)
            .build();
    }
    
    // Helper methods

    private ProbeResult probeModels(String baseUrl, String apiKey) {
        try {
            URI modelsUri = URI.create(baseUrl + "models");
            HttpRequest httpRequest = HttpRequest.newBuilder(modelsUri)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .GET()
                .timeout(Duration.ofSeconds(8))
                .build();

            HttpResponse<String> response = healthCheckClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            int statusCode = response.statusCode();
            boolean ok = statusCode >= 200 && statusCode < 300;
            return new ProbeResult(ok, statusCode, "HTTP " + statusCode);
        } catch (Exception e) {
            return new ProbeResult(false, -1, e.getMessage());
        }
    }

    private ProbeResult probeChatCompletions(String baseUrl, String apiKey, String model) {
        try {
            URI chatUri = URI.create(baseUrl + "chat/completions");
            String effectiveModel = model == null || model.isBlank() ? "gpt-4o-mini" : model;
            String requestBody = String.format(
                "{\"model\":\"%s\",\"messages\":[{\"role\":\"user\",\"content\":\"ping\"}],\"max_tokens\":1,\"temperature\":0}",
                escapeJson(effectiveModel)
            );

            HttpRequest httpRequest = HttpRequest.newBuilder(chatUri)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .timeout(Duration.ofSeconds(10))
                .build();

            HttpResponse<String> response = healthCheckClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
            int statusCode = response.statusCode();
            boolean ok = statusCode >= 200 && statusCode < 300;
            return new ProbeResult(ok, statusCode, "HTTP " + statusCode);
        } catch (Exception e) {
            return new ProbeResult(false, -1, e.getMessage());
        }
    }

    private String escapeJson(String text) {
        return text
            .replace("\\", "\\\\")
            .replace("\"", "\\\"");
    }

    private record ProbeResult(boolean ok, int statusCode, String message) {
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private IAgent resolveAgent(String agentId) {
        if (agentId == null || agentId.isBlank()) {
            return agentRegistry.getRequiredOrDefault("chatbot");
        }
        return agentRegistry.getAgent(agentId).orElse(null);
    }
    
    private String extractLastUserMessage(List<LLMMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return null;
        }
        
        for (int i = messages.size() - 1; i >= 0; i--) {
            LLMMessage msg = messages.get(i);
            if ("user".equals(msg.getRole())) {
                return msg.getContent();
            }
        }
        
        return null;
    }
    
    private String extractLastAssistantMessage(ChatbotState state) {
        if (state.getMessages() == null || state.getMessages().isEmpty()) {
            return "";
        }
        
        for (int i = state.getMessages().size() - 1; i >= 0; i--) {
            var msg = state.getMessages().get(i);
            if (msg instanceof AiMessage am) {
                return am.text() != null ? am.text() : "";
            }
        }
        
        return "";
    }

    private List<Attachment> toStateAttachments(List<com.yuxi.api.agent.dto.Attachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return List.of();
        }

        return attachments.stream()
            .filter(a -> a != null)
            .map(a -> Attachment.builder()
                .fileId(a.getFileId())
                .fileName(a.getFileName())
                .mimeType(a.getMimeType())
                .content(a.getContent())
                .build())
            .collect(Collectors.toList());
    }
}
