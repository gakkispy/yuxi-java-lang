package com.yuxi.chatservice.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MultipartFile;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.api.agent.AgentService;
import com.yuxi.api.agent.dto.ExecuteAgentSyncRequest;
import com.yuxi.api.agent.dto.ExecuteAgentSyncResponse;
import com.yuxi.api.common.Status;
import com.yuxi.chatservice.dto.AttachmentLimitsDto;
import com.yuxi.chatservice.dto.AttachmentListResponseDto;
import com.yuxi.chatservice.dto.AttachmentResponseDto;
import com.yuxi.chatservice.dto.CallCompatRequestDto;
import com.yuxi.chatservice.dto.ImageUploadResponseDto;
import com.yuxi.chatservice.dto.MessageFeedbackRequestDto;
import com.yuxi.chatservice.dto.MessageFeedbackResponseDto;
import com.yuxi.chatservice.dto.MessageInfoDto;
import com.yuxi.chatservice.dto.ModelsResponseDto;
import com.yuxi.chatservice.dto.SessionResponseDto;
import com.yuxi.chatservice.dto.ThreadCreateRequestDto;
import com.yuxi.chatservice.dto.ThreadResponseDto;
import com.yuxi.chatservice.dto.ThreadUpdateRequestDto;
import com.yuxi.chatservice.dto.agent.AgentStateDataDto;
import com.yuxi.chatservice.service.AgentManagementService;
import com.yuxi.chatservice.service.ChatAttachmentService;
import com.yuxi.chatservice.service.ChatService;
import com.yuxi.chatservice.service.ImageUploadService;
import com.yuxi.chatservice.service.MessageFeedbackService;
import com.yuxi.chatservice.service.SessionService;
import com.yuxi.common.dto.Result;
import com.yuxi.common.exception.BusinessException;

@ExtendWith(MockitoExtension.class)
class ChatControllerBehaviorTest {

    @Mock
    private SessionService sessionService;
    @Mock
    private ChatService chatService;
    @Mock
    private ChatAttachmentService chatAttachmentService;
    @Mock
    private MessageFeedbackService messageFeedbackService;
    @Mock
    private ImageUploadService imageUploadService;
    @Mock
    private AgentManagementService agentManagementService;
    @Mock
    private AgentService agentService;

    private ChatController controller;

    @BeforeEach
    void setUp() {
        controller = new ChatController(
            sessionService,
            chatService,
            chatAttachmentService,
            messageFeedbackService,
            imageUploadService,
            agentManagementService,
            agentService,
            new ObjectMapper()
        );
    }

    @Test
    void callCompatibility_raw_success_returnsRawPayload() {
        CallCompatRequestDto request = new CallCompatRequestDto();
        request.setQuery("hello");
        Map<String, Object> meta = new HashMap<>();
        meta.put("request_id", "req-1");
        meta.put("agent_id", "agent-a");
        meta.put("thread_id", "thread-a");
        request.setMeta(meta);

        when(agentService.executeAgentSync(any())).thenReturn(
            ExecuteAgentSyncResponse.builder()
                .status(Status.success())
                .message("answer")
                .build()
        );

        ResponseEntity<Object> response = controller.callCompatibility(request, true, 1001);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Object body = response.getBody();
        assertNotNull(body);
        assertInstanceOf(Map.class, body);
        Map<?, ?> payload = (Map<?, ?>) body;
        assertEquals("answer", payload.get("response"));
        assertEquals("req-1", payload.get("request_id"));
    }

    @Test
    void callCompatibility_raw_error_returnsHttpErrorAndDetail() {
        CallCompatRequestDto request = new CallCompatRequestDto();
        request.setQuery("hello");
        Map<String, Object> meta = new HashMap<>();
        meta.put("request_id", "req-2");
        request.setMeta(meta);

        when(agentManagementService.getDefaultAgentId()).thenReturn("agent-default");
        when(agentService.executeAgentSync(any())).thenReturn(
            ExecuteAgentSyncResponse.builder()
                .status(Status.forbidden("no permission"))
                .message(null)
                .build()
        );

        ResponseEntity<Object> response = controller.callCompatibility(request, true, 1002);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        Object body = response.getBody();
        assertNotNull(body);
        assertInstanceOf(Map.class, body);
        Map<?, ?> payload = (Map<?, ?>) body;
        assertEquals("no permission", payload.get("detail"));
        assertEquals("req-2", payload.get("request_id"));
    }

    @Test
    void callCompatibility_prefersModelSpec_andPropagatesProviderAndModelName() {
        CallCompatRequestDto request = new CallCompatRequestDto();
        request.setQuery("hello");
        Map<String, Object> meta = new HashMap<>();
        meta.put("request_id", "req-m1");
        meta.put("agent_id", "agent-a");
        meta.put("thread_id", "thread-a");
        meta.put("model_provider", "openai");
        meta.put("model_name", "gpt-4o");
        meta.put("model", "fallback-model");
        meta.put("model_spec", "spec-model");
        request.setMeta(meta);

        when(agentService.executeAgentSync(any())).thenReturn(
            ExecuteAgentSyncResponse.builder()
                .status(Status.success())
                .message("answer")
                .build()
        );

        controller.callCompatibility(request, true, 1006);

        ArgumentCaptor<ExecuteAgentSyncRequest> captor = ArgumentCaptor.forClass(ExecuteAgentSyncRequest.class);
        verify(agentService).executeAgentSync(captor.capture());
        ExecuteAgentSyncRequest sent = captor.getValue();

        assertEquals("openai", sent.getProvider());
        assertEquals("gpt-4o", sent.getModelName());
        assertEquals("spec-model", sent.getModel());
    }

    @Test
    void callCompatibility_wrapped_error_returnsResultEnvelope() {
        CallCompatRequestDto request = new CallCompatRequestDto();
        request.setQuery("hello");
        request.setMeta(Map.of("request_id", "req-3", "agent_id", "agent-a", "thread_id", "thread-a"));

        when(agentService.executeAgentSync(any())).thenReturn(
            ExecuteAgentSyncResponse.builder()
                .status(Status.notFound("agent not found"))
                .build()
        );

        ResponseEntity<Object> response = controller.callCompatibility(request, false, 1003);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Object body = response.getBody();
        assertNotNull(body);
        assertInstanceOf(Result.class, body);
        Result<?> result = (Result<?>) body;
        assertEquals(404, result.getCode());
        assertEquals("agent not found", result.getMessage());
    }

    @Test
    void getChatModels_nonAdmin_returns403Result() {
        Result<ModelsResponseDto> result = controller.getChatModels("openai", "user");

        assertEquals(403, result.getCode());
        assertTrue(result.getMessage().contains("Admin role required"));
    }

    @Test
    void smoke_threadCrud_paths_returnSuccess() {
        Integer userId = 2001;

        ThreadCreateRequestDto createRequest = new ThreadCreateRequestDto();
        createRequest.setAgentId("agent-a");
        createRequest.setTitle("t1");

        SessionResponseDto created = SessionResponseDto.builder()
            .sessionId("thread-1")
            .agentId("agent-a")
            .title("t1")
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .build();

        when(sessionService.createSession(any())).thenReturn(created);
        when(sessionService.listSessionsByAgent(userId, "agent-a")).thenReturn(List.of(created));
        when(sessionService.updateSession("thread-1", userId, "t2")).thenReturn(
            SessionResponseDto.builder()
                .sessionId("thread-1")
                .agentId("agent-a")
                .title("t2")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build()
        );

        Result<ThreadResponseDto> createResult = controller.createThread(createRequest, userId);
        Result<List<ThreadResponseDto>> listResult = controller.listThreads("agent-a", userId);

        ThreadUpdateRequestDto updateRequest = new ThreadUpdateRequestDto();
        updateRequest.setTitle("t2");
        Result<ThreadResponseDto> updateResult = controller.updateThread("thread-1", updateRequest, userId);
        Result<Void> deleteResult = controller.deleteThread("thread-1", userId);

        assertEquals(200, createResult.getCode());
        assertEquals("thread-1", createResult.getData().getId());
        assertEquals(200, listResult.getCode());
        assertEquals(1, listResult.getData().size());
        assertEquals(200, updateResult.getCode());
        assertEquals("t2", updateResult.getData().getTitle());
        assertEquals(200, deleteResult.getCode());
        verify(sessionService).deleteSession("thread-1", userId);
    }

    @Test
    void smoke_attachment_paths_returnSuccess() {
        Integer userId = 2002;
        MultipartFile file = mock(MultipartFile.class);

        AttachmentResponseDto attachment = AttachmentResponseDto.builder()
            .fileId("f1")
            .fileName("a.txt")
            .fileType("text/plain")
            .fileSize(12L)
            .status("uploaded")
            .uploadedAt("2026-03-04T10:00:00")
            .truncated(false)
            .build();

        AttachmentListResponseDto listResponse = AttachmentListResponseDto.builder()
            .attachments(List.of(attachment))
            .limits(AttachmentLimitsDto.builder()
                .allowedExtensions(List.of("txt", "md"))
                .maxSizeBytes(10485760L)
                .build())
            .build();

        when(chatAttachmentService.uploadAttachment("thread-2", userId, file)).thenReturn(attachment);
        when(chatAttachmentService.listAttachments("thread-2", userId)).thenReturn(listResponse);

        Result<AttachmentResponseDto> uploadResult = controller.uploadThreadAttachment("thread-2", file, userId);
        Result<AttachmentListResponseDto> listResult = controller.listThreadAttachments("thread-2", userId);
        Result<Void> deleteResult = controller.deleteThreadAttachment("thread-2", "f1", userId);

        assertEquals(200, uploadResult.getCode());
        assertEquals("f1", uploadResult.getData().getFileId());
        assertEquals(200, listResult.getCode());
        assertEquals(1, listResult.getData().getAttachments().size());
        assertEquals(200, deleteResult.getCode());
        verify(chatAttachmentService).deleteAttachment("thread-2", "f1", userId);
    }

    @Test
    void smoke_feedback_paths_returnSuccess() {
        Integer userId = 2003;
        MessageFeedbackRequestDto request = new MessageFeedbackRequestDto();
        request.setRating("like");

        MessageFeedbackResponseDto feedback = MessageFeedbackResponseDto.builder()
            .id(1L)
            .messageId("m-1")
            .rating("like")
            .reason(null)
            .createdAt("2026-03-04T10:00:00")
            .build();

        when(messageFeedbackService.submitFeedback("m-1", userId, request)).thenReturn(feedback);
        when(messageFeedbackService.getFeedback("m-1", userId)).thenReturn(feedback);

        Result<MessageFeedbackResponseDto> submitResult = controller.submitMessageFeedback("m-1", request, userId);
        Result<MessageFeedbackResponseDto> getResult = controller.getMessageFeedback("m-1", userId);

        assertEquals(200, submitResult.getCode());
        assertEquals("like", submitResult.getData().getRating());
        assertEquals(200, getResult.getCode());
        assertEquals("m-1", getResult.getData().getMessageId());
    }

    @Test
    void smoke_imageUpload_path_returnsSuccess() {
        Integer userId = 2004;
        MultipartFile file = mock(MultipartFile.class);

        ImageUploadResponseDto imageResponse = ImageUploadResponseDto.builder()
            .success(true)
            .imageContent("base64")
            .width(10)
            .height(10)
            .mimeType("image/png")
            .sizeBytes(128L)
            .build();

        when(imageUploadService.uploadImage(file)).thenReturn(imageResponse);

        Result<ImageUploadResponseDto> result = controller.uploadImage(file, userId);

        assertEquals(200, result.getCode());
        assertTrue(result.getData().isSuccess());
        assertEquals("image/png", result.getData().getMimeType());
    }

    @Test
    void smoke_history_and_state_paths_returnSuccess() {
        Integer userId = 2005;
        AgentStateDataDto state = AgentStateDataDto.builder()
            .agentId("agent-a")
            .threadId("thread-5")
            .messageCount(3)
            .completed(false)
            .build();

        MessageInfoDto msg = MessageInfoDto.builder()
            .messageId("m-5")
            .role("assistant")
            .content("hello")
            .createdAt(LocalDateTime.now())
            .build();

        when(agentManagementService.getAgentState(userId, "agent-a", "thread-5")).thenReturn(state);
        when(chatService.getChatHistory("thread-5", userId)).thenReturn(List.of(msg));

        Result<List<MessageInfoDto>> historyResult = controller.getAgentHistory("agent-a", "thread-5", userId);
        Result<AgentStateDataDto> stateResult = controller.getAgentState("agent-a", "thread-5", userId);

        assertEquals(200, historyResult.getCode());
        assertEquals(1, historyResult.getData().size());
        assertEquals("m-5", historyResult.getData().get(0).getMessageId());
        assertEquals(200, stateResult.getCode());
        assertEquals("agent-a", stateResult.getData().getAgentId());
        assertEquals("thread-5", stateResult.getData().getThreadId());
    }

    @Test
    void smoke_attachment_upload_error_mapsToResultError() {
        Integer userId = 2010;
        MultipartFile file = mock(MultipartFile.class);

        when(chatAttachmentService.uploadAttachment("thread-e1", userId, file))
            .thenThrow(new BusinessException(422, "File extension is not allowed"));

        Result<AttachmentResponseDto> result = controller.uploadThreadAttachment("thread-e1", file, userId);

        assertEquals(422, result.getCode());
        assertEquals("File extension is not allowed", result.getMessage());
    }

    @Test
    void smoke_feedback_submit_error_mapsToResultError() {
        Integer userId = 2011;
        MessageFeedbackRequestDto request = new MessageFeedbackRequestDto();
        request.setRating("bad");

        when(messageFeedbackService.submitFeedback("m-e1", userId, request))
            .thenThrow(new BusinessException(422, "rating must be like or dislike"));

        Result<MessageFeedbackResponseDto> result = controller.submitMessageFeedback("m-e1", request, userId);

        assertEquals(422, result.getCode());
        assertEquals("rating must be like or dislike", result.getMessage());
    }

    @Test
    void smoke_agent_history_error_mapsToResultError() {
        Integer userId = 2012;

        when(agentManagementService.getAgentState(userId, "agent-e1", "thread-e1"))
            .thenThrow(new BusinessException(403, "Forbidden"));

        Result<List<MessageInfoDto>> result = controller.getAgentHistory("agent-e1", "thread-e1", userId);

        assertEquals(403, result.getCode());
        assertEquals("Forbidden", result.getMessage());
    }
}
