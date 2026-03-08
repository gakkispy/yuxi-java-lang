package com.yuxi.agentservice.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.agentservice.dto.InterruptedResponse;
import com.yuxi.agentservice.service.AgentOrchestratorService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

@Slf4j
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentInterruptController {

    private final AgentOrchestratorService orchestratorService;

    @GetMapping("/interrupt/{threadId}")
    public ResponseEntity<Map<String, Object>> getPendingInterrupt(@PathVariable String threadId) {
        InterruptedResponse pending = orchestratorService.getPendingInterrupt(threadId);
        if (pending == null) {
            return ResponseEntity.status(404).body(Map.of(
                "success", false,
                "error", "No pending interrupt found"
            ));
        }
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("interrupt", pending);
        return ResponseEntity.ok(response);
    }

    @PostMapping(value = "/resume", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Map<String, Object>>> resume(@RequestBody ResumeRequest request) {
        log.info("HTTP resume interrupt request - threadId: {}, approval={}", request.getThreadId(), request.getApproval());
        boolean approval = request.getApproval() == null || request.getApproval();
        return orchestratorService.resumeInterrupted(request.getThreadId(), approval, request.getFeedback());
    }

    @PostMapping("/reject")
    public ResponseEntity<Map<String, Object>> reject(@RequestBody RejectRequest request) {
        log.info("HTTP reject interrupt request - threadId: {}", request.getThreadId());
        InterruptedResponse rejected = orchestratorService.rejectInterrupted(request.getThreadId(), request.getFeedback());
        if (rejected == null) {
            return ResponseEntity.status(404).body(Map.of(
                "success", false,
                "error", "No pending interrupt found"
            ));
        }

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("result", rejected);
        return ResponseEntity.ok(response);
    }

    public static class ResumeRequest {
        private String threadId;
        private Boolean approval;
        private String feedback;

        public String getThreadId() {
            return threadId;
        }

        public void setThreadId(String threadId) {
            this.threadId = threadId;
        }

        public Boolean getApproval() {
            return approval;
        }

        public void setApproval(Boolean approval) {
            this.approval = approval;
        }

        public String getFeedback() {
            return feedback;
        }

        public void setFeedback(String feedback) {
            this.feedback = feedback;
        }
    }

    public static class RejectRequest {
        private String threadId;
        private String feedback;

        public String getThreadId() {
            return threadId;
        }

        public void setThreadId(String threadId) {
            this.threadId = threadId;
        }

        public String getFeedback() {
            return feedback;
        }

        public void setFeedback(String feedback) {
            this.feedback = feedback;
        }
    }
}
