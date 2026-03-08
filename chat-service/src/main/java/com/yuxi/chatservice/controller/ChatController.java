package com.yuxi.chatservice.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.api.agent.AgentService;
import com.yuxi.api.agent.dto.ExecuteAgentSyncRequest;
import com.yuxi.api.agent.dto.ExecuteAgentSyncResponse;
import com.yuxi.api.agent.dto.GetAgentInfoRequest;
import com.yuxi.api.agent.dto.GetAgentInfoResponse;
import com.yuxi.api.agent.dto.ListAgentsRequest;
import com.yuxi.api.agent.dto.ListAgentsResponse;
import com.yuxi.api.common.Status;
import com.yuxi.api.system.SystemService;
import com.yuxi.api.system.dto.GetConfigRequest;
import com.yuxi.api.system.dto.GetConfigResponse;
import com.yuxi.api.system.dto.ListProvidersRequest;
import com.yuxi.api.system.dto.ListProvidersResponse;
import com.yuxi.api.system.dto.ProviderInfo;
import com.yuxi.api.system.dto.UpdateConfigRequest;
import com.yuxi.api.system.dto.UpdateConfigResponse;
import com.yuxi.chatservice.dto.AttachmentListResponseDto;
import com.yuxi.chatservice.dto.AttachmentResponseDto;
import com.yuxi.chatservice.dto.CallCompatRequestDto;
import com.yuxi.chatservice.dto.ChatRequestDto;
import com.yuxi.chatservice.dto.CreateSessionRequest;
import com.yuxi.chatservice.dto.ImageUploadResponseDto;
import com.yuxi.chatservice.dto.MessageFeedbackRequestDto;
import com.yuxi.chatservice.dto.MessageFeedbackResponseDto;
import com.yuxi.chatservice.dto.MessageInfoDto;
import com.yuxi.chatservice.dto.ModelsResponseDto;
import com.yuxi.chatservice.dto.SessionResponseDto;
import com.yuxi.chatservice.dto.ThreadCreateRequestDto;
import com.yuxi.chatservice.dto.ThreadResponseDto;
import com.yuxi.chatservice.dto.ThreadUpdateRequestDto;
import com.yuxi.chatservice.dto.agent.AgentChatRequestDto;
import com.yuxi.chatservice.dto.agent.AgentConfigCreateRequestDto;
import com.yuxi.chatservice.dto.agent.AgentConfigDataDto;
import com.yuxi.chatservice.dto.agent.AgentConfigUpdateRequestDto;
import com.yuxi.chatservice.dto.agent.AgentConfigsDataDto;
import com.yuxi.chatservice.dto.agent.AgentResumeRequestDto;
import com.yuxi.chatservice.dto.agent.AgentRuntimeConfigDataDto;
import com.yuxi.chatservice.dto.agent.AgentStateDataDto;
import com.yuxi.chatservice.dto.agent.DefaultAgentDataDto;
import com.yuxi.chatservice.dto.agent.GetAgentInfoDataDto;
import com.yuxi.chatservice.dto.agent.GetAgentInfoRequestDto;
import com.yuxi.chatservice.dto.agent.ListAgentsDataDto;
import com.yuxi.chatservice.dto.agent.ListAgentsRequestDto;
import com.yuxi.chatservice.dto.agent.SaveAgentConfigRequestDto;
import com.yuxi.chatservice.dto.agent.SetDefaultAgentDataDto;
import com.yuxi.chatservice.dto.agent.SetDefaultAgentRequestDto;
import com.yuxi.chatservice.service.AgentManagementService;
import com.yuxi.chatservice.service.ChatAttachmentService;
import com.yuxi.chatservice.service.ChatService;
import com.yuxi.chatservice.service.ImageUploadService;
import com.yuxi.chatservice.service.MessageFeedbackService;
import com.yuxi.chatservice.service.SessionService;
import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.dto.Result;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.util.IdGenerator;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Chat REST Controller
 */
@Tag(name = "Chat", description = "Chat Management")
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private static final String CHAT_MODELS_CATEGORY = "chat_models";
    
    private final SessionService sessionService;
    private final ChatService chatService;
    private final ChatAttachmentService chatAttachmentService;
    private final MessageFeedbackService messageFeedbackService;
    private final ImageUploadService imageUploadService;
    private final AgentManagementService agentManagementService;
    private final AgentService agentService;
    private final ObjectMapper objectMapper;

    @DubboReference(check = false)
    private SystemService systemService;
    
    @Operation(summary = "Create Session")
    @PostMapping("/sessions")
    public Result<SessionResponseDto> createSession(@Valid @RequestBody CreateSessionRequest request) {
        return Result.success(sessionService.createSession(request));
    }
    
    @Operation(summary = "Get Session")
    @GetMapping("/sessions/{sessionId}")
    public Result<SessionResponseDto> getSession(
        @PathVariable String sessionId,
        @RequestAttribute("userId") Integer userId
    ) {
        return Result.success(sessionService.getSession(sessionId, userId));
    }
    
    @Operation(summary = "List Sessions")
    @GetMapping("/sessions")
    public Result<PageResponse<SessionResponseDto>> listSessions(
        @RequestAttribute("userId") Integer userId,
        @Valid PageRequest pageRequest
    ) {
        return Result.success(sessionService.listSessions(userId, pageRequest));
    }
    
    @Operation(summary = "Delete Session")
    @DeleteMapping("/sessions/{sessionId}")
    public Result<Void> deleteSession(
        @PathVariable String sessionId,
        @RequestAttribute("userId") Integer userId
    ) {
        sessionService.deleteSession(sessionId, userId);
        return Result.success();
    }

    @Operation(summary = "Create Thread (alias)")
    @PostMapping("/thread")
    public Result<ThreadResponseDto> createThread(
        @Valid @RequestBody ThreadCreateRequestDto request,
        @RequestAttribute("userId") Integer userId
    ) {
        CreateSessionRequest createSessionRequest = new CreateSessionRequest();
        createSessionRequest.setUserId(userId);
        createSessionRequest.setAgentId(request.getAgentId());
        createSessionRequest.setTitle(request.getTitle());
        SessionResponseDto created = sessionService.createSession(createSessionRequest);
        return Result.success(toThreadResponse(created, userId));
    }

    @Operation(summary = "List Threads (alias)")
    @GetMapping("/threads")
    public Result<List<ThreadResponseDto>> listThreads(
        @RequestParam(name = "agent_id") String agentId,
        @RequestAttribute("userId") Integer userId
    ) {
        List<ThreadResponseDto> threads = sessionService.listSessionsByAgent(userId, agentId)
            .stream()
            .map(session -> toThreadResponse(session, userId))
            .toList();
        return Result.success(threads);
    }

    @Operation(summary = "Delete Thread (alias)")
    @DeleteMapping("/thread/{threadId}")
    public Result<Void> deleteThread(
        @PathVariable("threadId") String threadId,
        @RequestAttribute("userId") Integer userId
    ) {
        sessionService.deleteSession(threadId, userId);
        return Result.success();
    }

    @Operation(summary = "Update Thread (alias)")
    @PutMapping("/thread/{threadId}")
    public Result<ThreadResponseDto> updateThread(
        @PathVariable("threadId") String threadId,
        @RequestBody ThreadUpdateRequestDto request,
        @RequestAttribute("userId") Integer userId
    ) {
        SessionResponseDto updated = sessionService.updateSession(threadId, userId, request.getTitle());
        return Result.success(toThreadResponse(updated, userId));
    }

    @Operation(summary = "Get Chat Models")
    @GetMapping("/models")
    public Result<ModelsResponseDto> getChatModels(
        @RequestParam("model_provider") String modelProvider,
        @RequestAttribute(value = "userRole", required = false) String userRole
    ) {
        if (!isAdminRole(userRole)) {
            return Result.error(403, "Admin role required");
        }
        List<String> models = resolveModels(modelProvider);
        if (models == null) {
            return Result.error(404, "Model provider not found: " + modelProvider);
        }
        return Result.success(ModelsResponseDto.builder().models(models).build());
    }

    @Operation(summary = "Update Chat Models")
    @PostMapping("/models/update")
    public Result<ModelsResponseDto> updateChatModels(
        @RequestParam("model_provider") String modelProvider,
        @RequestBody List<String> modelNames,
        @RequestAttribute("userId") Integer userId,
        @RequestAttribute(value = "userRole", required = false) String userRole
    ) {
        if (!isAdminRole(userRole)) {
            return Result.error(403, "Admin role required");
        }
        try {
            Map<String, String> updateConfig = new HashMap<>();
            updateConfig.put(modelProvider, objectMapper.writeValueAsString(modelNames));

            UpdateConfigRequest request = new UpdateConfigRequest();
            request.setCategory(CHAT_MODELS_CATEGORY);
            request.setConfig(updateConfig);
            request.setUserId(userId);

            UpdateConfigResponse response = systemService.updateConfig(request);
            Result<ModelsResponseDto> errorResult = toErrorResult(response != null ? response.getStatus() : null, "Failed to update models");
            if (errorResult != null) {
                return errorResult;
            }

            return Result.success(ModelsResponseDto.builder().models(modelNames).build());
        } catch (Exception e) {
            return Result.error(500, "Failed to update models: " + e.getMessage());
        }
    }

    @Operation(summary = "Call Model Compatibility")
    @PostMapping("/call")
    public ResponseEntity<Object> callCompatibility(
        @Valid @RequestBody CallCompatRequestDto request,
        @RequestParam(value = "raw", required = false, defaultValue = "false") boolean raw,
        @RequestAttribute("userId") Integer userId
    ) {
        Map<String, Object> meta = request.getMeta() != null ? new HashMap<>(request.getMeta()) : new HashMap<>();
        String requestId = getStringConfig(meta, "request_id");
        if (requestId == null || requestId.isBlank()) {
            requestId = IdGenerator.uuid();
        }

        String agentId = getStringConfig(meta, "agent_id");
        if (agentId == null || agentId.isBlank()) {
            agentId = agentManagementService.getDefaultAgentId();
        }

        String sessionId = getStringConfig(meta, "thread_id");
        if (sessionId == null || sessionId.isBlank()) {
            sessionId = IdGenerator.uuid();
        }

        ExecuteAgentSyncRequest agentRequest = ExecuteAgentSyncRequest.builder()
            .agentId(agentId)
            .message(request.getQuery())
            .sessionId(sessionId)
            .userId(userId)
            .provider(getStringConfig(meta, "model_provider"))
            .modelName(getStringConfig(meta, "model_name"))
            .model(getFirstNonBlank(
                getStringConfig(meta, "model_spec"),
                getStringConfig(meta, "model")
            ))
            .systemPrompt(getStringConfig(meta, "system_prompt"))
            .knowledgeBaseIds(getStringListConfig(meta, "knowledges"))
            .tools(getStringListConfig(meta, "tools"))
            .mcps(getStringListConfig(meta, "mcps"))
            .build();

        ExecuteAgentSyncResponse response = agentService.executeAgentSync(agentRequest);
        Result<Map<String, Object>> errorResult = toErrorResult(
            response != null ? response.getStatus() : null,
            "Failed to call agent"
        );
        if (errorResult != null) {
            if (raw) {
                Map<String, Object> error = new HashMap<>();
                error.put("detail", errorResult.getMessage());
                error.put("request_id", requestId);
                HttpStatus status = HttpStatus.resolve(errorResult.getCode());
                if (status == null) {
                    status = HttpStatus.INTERNAL_SERVER_ERROR;
                }
                return ResponseEntity.status(status).body(error);
            }
            return ResponseEntity.ok(errorResult);
        }

        Map<String, Object> data = new HashMap<>();
        data.put("response", response != null ? response.getMessage() : "");
        data.put("request_id", requestId);
        if (raw) {
            return ResponseEntity.ok(data);
        }
        return ResponseEntity.ok(Result.success(data));
    }

    @Operation(summary = "Upload Thread Attachment")
    @PostMapping(value = "/thread/{threadId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<AttachmentResponseDto> uploadThreadAttachment(
        @PathVariable("threadId") String threadId,
        @RequestParam("file") MultipartFile file,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(chatAttachmentService.uploadAttachment(threadId, userId, file));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "List Thread Attachments")
    @GetMapping("/thread/{threadId}/attachments")
    public Result<AttachmentListResponseDto> listThreadAttachments(
        @PathVariable("threadId") String threadId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(chatAttachmentService.listAttachments(threadId, userId));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Delete Thread Attachment")
    @DeleteMapping("/thread/{threadId}/attachments/{fileId}")
    public Result<Void> deleteThreadAttachment(
        @PathVariable("threadId") String threadId,
        @PathVariable("fileId") String fileId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            chatAttachmentService.deleteAttachment(threadId, fileId, userId);
            return Result.success();
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Submit Message Feedback")
    @PostMapping("/message/{messageId}/feedback")
    public Result<MessageFeedbackResponseDto> submitMessageFeedback(
        @PathVariable("messageId") String messageId,
        @Valid @RequestBody MessageFeedbackRequestDto request,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(messageFeedbackService.submitFeedback(messageId, userId, request));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Get Message Feedback")
    @GetMapping("/message/{messageId}/feedback")
    public Result<MessageFeedbackResponseDto> getMessageFeedback(
        @PathVariable("messageId") String messageId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(messageFeedbackService.getFeedback(messageId, userId));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Upload Image")
    @PostMapping(value = "/image/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<ImageUploadResponseDto> uploadImage(
        @RequestParam("file") MultipartFile file,
        @RequestAttribute("userId") Integer userId
    ) {
        return Result.success(imageUploadService.uploadImage(file));
    }
    
    @Operation(summary = "Stream Chat (SSE)")
    @PostMapping("/stream")
    public SseEmitter streamChat(
        @Valid @RequestBody ChatRequestDto request,
        @RequestAttribute("userId") Integer userId
    ) {
        request.setUserId(userId);
        return chatService.streamChat(request);
    }
    
    @Operation(summary = "Get Chat History")
    @GetMapping("/sessions/{sessionId}/history")
    public Result<List<MessageInfoDto>> getChatHistory(
        @PathVariable String sessionId,
        @RequestAttribute("userId") Integer userId
    ) {
        return Result.success(chatService.getChatHistory(sessionId, userId));
    }

    @Operation(summary = "List Agents")
    @GetMapping("/agent")
    public Result<ListAgentsDataDto> listAgents(@Valid ListAgentsRequestDto request) {
        ListAgentsResponse response = agentService.listAgents(toApiListAgentsRequest(request));
        Result<ListAgentsDataDto> errorResult = toErrorResult(response != null ? response.getStatus() : null, "Failed to list agents");
        if (errorResult != null) {
            return errorResult;
        }

        return Result.success(ListAgentsDataDto.builder()
            .agents(response.getAgents() != null ? response.getAgents() : List.of())
            .build());
    }

    @Operation(summary = "Get Default Agent")
    @GetMapping("/default_agent")
    public Result<DefaultAgentDataDto> getDefaultAgent() {
        String defaultAgentId = agentManagementService.getDefaultAgentId();
        return Result.success(DefaultAgentDataDto.builder().defaultAgentId(defaultAgentId).build());
    }

    @Operation(summary = "Set Default Agent")
    @PostMapping("/set_default_agent")
    public Result<SetDefaultAgentDataDto> setDefaultAgent(@Valid @RequestBody SetDefaultAgentRequestDto request) {
        try {
            String defaultAgentId = agentManagementService.setDefaultAgentId(request.getAgentId());
            return Result.success(SetDefaultAgentDataDto.builder()
                .success(true)
                .defaultAgentId(defaultAgentId)
                .build());
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Get Agent Info")
    @GetMapping("/agent/{agentId}")
    public Result<GetAgentInfoDataDto> getAgentInfo(@PathVariable String agentId) {
        GetAgentInfoRequestDto request = GetAgentInfoRequestDto.builder().agentId(agentId).build();
        GetAgentInfoResponse response = agentService.getAgentInfo(toApiGetAgentInfoRequest(request));
        Result<GetAgentInfoDataDto> errorResult = toErrorResult(response != null ? response.getStatus() : null, "Failed to get agent info");
        if (errorResult != null) {
            return errorResult;
        }

        return Result.success(GetAgentInfoDataDto.builder()
            .agent(response.getAgent())
            .build());
    }

    @Operation(summary = "List Agent Configs")
    @GetMapping("/agent/{agentId}/configs")
    public Result<AgentConfigsDataDto> listAgentConfigs(
        @PathVariable String agentId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(AgentConfigsDataDto.builder()
                .configs(agentManagementService.listConfigs(userId, agentId))
                .build());
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Get Agent Config")
    @GetMapping("/agent/{agentId}/configs/{configId}")
    public Result<AgentConfigDataDto> getAgentConfig(
        @PathVariable String agentId,
        @PathVariable Long configId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(AgentConfigDataDto.builder()
                .config(agentManagementService.getConfig(userId, agentId, configId))
                .build());
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Create Agent Config")
    @PostMapping("/agent/{agentId}/configs")
    public Result<AgentConfigDataDto> createAgentConfig(
        @PathVariable String agentId,
        @Valid @RequestBody AgentConfigCreateRequestDto request,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(AgentConfigDataDto.builder()
                .config(agentManagementService.createConfig(userId, agentId, request))
                .build());
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Update Agent Config")
    @PutMapping("/agent/{agentId}/configs/{configId}")
    public Result<AgentConfigDataDto> updateAgentConfig(
        @PathVariable String agentId,
        @PathVariable Long configId,
        @RequestBody AgentConfigUpdateRequestDto request,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(AgentConfigDataDto.builder()
                .config(agentManagementService.updateConfig(userId, agentId, configId, request))
                .build());
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Set Default Agent Config")
    @PostMapping("/agent/{agentId}/configs/{configId}/set_default")
    public Result<AgentConfigDataDto> setDefaultAgentConfig(
        @PathVariable String agentId,
        @PathVariable Long configId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(AgentConfigDataDto.builder()
                .config(agentManagementService.setDefaultConfig(userId, agentId, configId))
                .build());
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Delete Agent Config")
    @DeleteMapping("/agent/{agentId}/configs/{configId}")
    public Result<SetDefaultAgentDataDto> deleteAgentConfig(
        @PathVariable String agentId,
        @PathVariable Long configId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            agentManagementService.deleteConfig(userId, agentId, configId);
            return Result.success(SetDefaultAgentDataDto.builder().success(true).build());
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Get Agent History")
    @GetMapping("/agent/{agentId}/history")
    public Result<List<MessageInfoDto>> getAgentHistory(
        @PathVariable String agentId,
        @RequestParam(name = "thread_id") String threadId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            agentManagementService.getAgentState(userId, agentId, threadId);
            return Result.success(chatService.getChatHistory(threadId, userId));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Get Agent State")
    @GetMapping("/agent/{agentId}/state")
    public Result<AgentStateDataDto> getAgentState(
        @PathVariable String agentId,
        @RequestParam(name = "thread_id") String threadId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(agentManagementService.getAgentState(userId, agentId, threadId));
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Agent Chat")
    @PostMapping("/agent/{agentId}")
    public SseEmitter chatAgent(
        @PathVariable String agentId,
        @Valid @RequestBody AgentChatRequestDto request,
        @RequestAttribute("userId") Integer userId
    ) {
        ChatRequestDto chatRequest = new ChatRequestDto();
        chatRequest.setSessionId(getStringConfig(request.getConfig(), "thread_id"));
        chatRequest.setAgentId(agentId);
        chatRequest.setMessage(request.getQuery());
        chatRequest.setKnowledgeBaseIds(getStringListConfig(request.getConfig(), "knowledges"));
        chatRequest.setModelProvider(getStringConfig(request.getConfig(), "model_provider"));
        chatRequest.setModelName(getStringConfig(request.getConfig(), "model_name"));
        chatRequest.setModel(getFirstNonBlank(
            getStringConfig(request.getConfig(), "model_spec"),
            getStringConfig(request.getConfig(), "model")
        ));
        chatRequest.setSystemPrompt(getStringConfig(request.getConfig(), "system_prompt"));
        chatRequest.setTools(getStringListConfig(request.getConfig(), "tools"));
        chatRequest.setMcps(getStringListConfig(request.getConfig(), "mcps"));
        chatRequest.setUserId(userId);
        return chatService.streamChat(chatRequest);
    }

    @Operation(summary = "Resume Agent Chat")
    @PostMapping("/agent/{agentId}/resume")
    public SseEmitter resumeAgentChat(
        @PathVariable String agentId,
        @Valid @RequestBody AgentResumeRequestDto request,
        @RequestAttribute("userId") Integer userId
    ) {
        String resumeMessage = Boolean.TRUE.equals(request.getApproved()) ? "resume approved" : "resume rejected";
        ChatRequestDto chatRequest = new ChatRequestDto();
        chatRequest.setSessionId(request.getThreadId());
        chatRequest.setAgentId(agentId);
        chatRequest.setMessage(resumeMessage);
        chatRequest.setKnowledgeBaseIds(getStringListConfig(request.getConfig(), "knowledges"));
        chatRequest.setModelProvider(getStringConfig(request.getConfig(), "model_provider"));
        chatRequest.setModelName(getStringConfig(request.getConfig(), "model_name"));
        chatRequest.setModel(getFirstNonBlank(
            getStringConfig(request.getConfig(), "model_spec"),
            getStringConfig(request.getConfig(), "model")
        ));
        chatRequest.setSystemPrompt(getStringConfig(request.getConfig(), "system_prompt"));
        chatRequest.setTools(getStringListConfig(request.getConfig(), "tools"));
        chatRequest.setMcps(getStringListConfig(request.getConfig(), "mcps"));
        chatRequest.setUserId(userId);
        return chatService.streamChat(chatRequest);
    }

    @Operation(summary = "Get Agent Runtime Config")
    @GetMapping("/agent/{agentId}/config")
    public Result<AgentRuntimeConfigDataDto> getAgentRuntimeConfig(
        @PathVariable String agentId,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            return Result.success(AgentRuntimeConfigDataDto.builder()
                .success(true)
                .config(agentManagementService.getRuntimeConfig(userId, agentId))
                .build());
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "Save Agent Runtime Config")
    @PostMapping("/agent/{agentId}/config")
    public Result<AgentRuntimeConfigDataDto> saveAgentRuntimeConfig(
        @PathVariable String agentId,
        @Valid @RequestBody SaveAgentConfigRequestDto request,
        @RequestAttribute("userId") Integer userId
    ) {
        try {
            agentManagementService.saveRuntimeConfig(userId, agentId, request.getConfig());
            return Result.success(AgentRuntimeConfigDataDto.builder()
                .success(true)
                .message("config saved")
                .build());
        } catch (BusinessException e) {
            return Result.error(e.getCode(), e.getMessage());
        }
    }

    private ListAgentsRequest toApiListAgentsRequest(ListAgentsRequestDto request) {
        return ListAgentsRequest.builder().build();
    }

    private ThreadResponseDto toThreadResponse(SessionResponseDto session, Integer userId) {
        return ThreadResponseDto.builder()
            .id(session.getSessionId())
            .userId(String.valueOf(userId))
            .agentId(session.getAgentId())
            .title(session.getTitle())
            .createdAt(session.getCreatedAt() != null ? session.getCreatedAt().toString() : null)
            .updatedAt(session.getUpdatedAt() != null ? session.getUpdatedAt().toString() : null)
            .build();
    }

    private List<String> resolveModels(String modelProvider) {
        try {
            GetConfigRequest request = new GetConfigRequest();
            request.setCategory(CHAT_MODELS_CATEGORY);
            GetConfigResponse response = systemService.getConfig(request);
            if (response != null
                && response.getStatus() != null
                && response.getStatus().getCode() != null
                && response.getStatus().getCode() == 200
                && response.getConfig() != null
                && response.getConfig().containsKey(modelProvider)) {
                return objectMapper.readValue(response.getConfig().get(modelProvider), new TypeReference<List<String>>() {});
            }

            ListProvidersRequest listProvidersRequest = new ListProvidersRequest();
            listProvidersRequest.setProviderType("llm");
            ListProvidersResponse providersResponse = systemService.listModelProviders(listProvidersRequest);
            if (providersResponse == null
                || providersResponse.getStatus() == null
                || providersResponse.getStatus().getCode() == null
                || providersResponse.getStatus().getCode() != 200
                || providersResponse.getProviders() == null) {
                return List.of();
            }

            return providersResponse.getProviders().stream()
                .filter(provider -> provider.getName() != null && provider.getName().equalsIgnoreCase(modelProvider))
                .findFirst()
                .map(ProviderInfo::getModels)
                .orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    private GetAgentInfoRequest toApiGetAgentInfoRequest(GetAgentInfoRequestDto request) {
        return GetAgentInfoRequest.builder()
            .agentId(request.getAgentId())
            .build();
    }

    private <T> Result<T> toErrorResult(Status status, String fallbackMessage) {
        if (status != null && status.getCode() != null && status.getCode() == 200) {
            return null;
        }

        int code = status != null && status.getCode() != null ? status.getCode() : 500;
        String message = status != null && status.getMessage() != null ? status.getMessage() : fallbackMessage;
        return Result.error(code, message);
    }

    private boolean isAdminRole(String userRole) {
        if (userRole == null || userRole.isBlank()) {
            return false;
        }
        return "admin".equalsIgnoreCase(userRole) || "superadmin".equalsIgnoreCase(userRole);
    }

    private String getStringConfig(java.util.Map<String, Object> config, String key) {
        if (config == null) {
            return null;
        }
        Object value = config.get(key);
        return value != null ? String.valueOf(value) : null;
    }

    private String getFirstNonBlank(String... values) {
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

    private List<String> getStringListConfig(java.util.Map<String, Object> config, String key) {
        if (config == null) {
            return List.of();
        }
        Object value = config.get(key);
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().map(String::valueOf).toList();
    }
}
