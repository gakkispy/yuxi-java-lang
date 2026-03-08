package com.yuxi.evaluation.controller;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.evaluation.domain.TestCase;
import com.yuxi.evaluation.domain.TestExecution;
import com.yuxi.evaluation.engine.EvaluationEngine;
import com.yuxi.evaluation.repository.TestCaseRepository;
import com.yuxi.evaluation.repository.TestExecutionRepository;
import com.yuxi.evaluation.service.EvaluationAsyncTaskService;
import com.yuxi.evaluation.service.EvaluationAsyncTaskService.TaskStatus;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/evaluation")
@RequiredArgsConstructor
public class EvaluationCompatController {

    private final TestCaseRepository testCaseRepository;
    private final TestExecutionRepository executionRepository;
    private final EvaluationEngine evaluationEngine;
    private final EvaluationAsyncTaskService asyncTaskService;
    private final ObjectMapper objectMapper;

    @GetMapping("/databases/{dbId}/benchmarks")
    public Flux<Map<String, Object>> listBenchmarks(@PathVariable("dbId") String dbId) {
        return testCaseRepository.findByCategory(dbId)
            .map(this::toBenchmarkResponse);
    }

    @GetMapping("/databases/{dbId}/benchmarks/{benchmarkId}")
    public Mono<Map<String, Object>> getBenchmark(
        @PathVariable("dbId") String dbId,
        @PathVariable("benchmarkId") UUID benchmarkId
    ) {
        return testCaseRepository.findById(benchmarkId)
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "benchmark not found")))
            .flatMap(testCase -> {
                if (!dbId.equals(testCase.getCategory())) {
                    return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "benchmark not found in db"));
                }
                return Mono.just(toBenchmarkResponse(testCase));
            });
    }

    @DeleteMapping("/benchmarks/{benchmarkId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteBenchmark(@PathVariable("benchmarkId") UUID benchmarkId) {
        return testCaseRepository.findById(benchmarkId)
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "benchmark not found")))
            .flatMap(existing -> testCaseRepository.deleteById(benchmarkId));
    }

    @PostMapping("/databases/{dbId}/run")
    public Mono<Map<String, Object>> runEvaluation(
        @PathVariable("dbId") String dbId,
        @RequestBody(required = false) RunRequest request,
        @RequestHeader(name = "x-user-id", required = false) String userIdHeader
    ) {
        String executedBy = normalizeUserId(userIdHeader, request != null ? request.getUserId() : null);

        Mono<List<UUID>> benchmarkIdsMono;
        if (request != null && request.getBenchmarkIds() != null && !request.getBenchmarkIds().isEmpty()) {
            benchmarkIdsMono = Mono.just(request.getBenchmarkIds());
        } else if (request != null && request.getBenchmarkId() != null) {
            benchmarkIdsMono = Mono.just(List.of(request.getBenchmarkId()));
        } else {
            benchmarkIdsMono = testCaseRepository.findByCategory(dbId)
                .map(TestCase::getTestCaseId)
                .collectList();
        }

        return benchmarkIdsMono
            .flatMapMany(ids -> Flux.fromIterable(ids)
                .flatMap(id -> {
                    String context = buildExecutionContext(dbId, id);
                    return evaluationEngine.executeTestCase(id, executedBy, context);
                }))
            .next()
            .map(execution -> {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("task_id", execution.getExecutionId().toString());
                data.put("db_id", dbId);

                Map<String, Object> response = new LinkedHashMap<>();
                response.put("message", "success");
                response.put("data", data);
                return response;
            })
            .switchIfEmpty(Mono.fromSupplier(() -> {
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("task_id", null);
                data.put("db_id", dbId);

                Map<String, Object> response = new LinkedHashMap<>();
                response.put("message", "success");
                response.put("data", data);
                return response;
            }));
    }

    @GetMapping("/databases/{dbId}/history")
    public Flux<Map<String, Object>> getHistory(@PathVariable("dbId") String dbId) {
        return executionRepository.findAll()
            .filter(execution -> containsDbId(execution.getExecutionContext(), dbId))
            .sort(Comparator.comparing(TestExecution::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
            .map(execution -> {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("db_id", dbId);
                result.put("task_id", execution.getExecutionId() != null ? execution.getExecutionId().toString() : null);
                result.put("benchmark_id", execution.getTestCaseId() != null ? execution.getTestCaseId().toString() : null);
                result.put("status", execution.getStatus() != null ? execution.getStatus().name().toLowerCase() : null);
                result.put("started_at", execution.getStartedAt());
                result.put("completed_at", execution.getCompletedAt());
                result.put("execution_time_ms", execution.getExecutionTimeMs());
                result.put("error", execution.getErrorMessage());
                return result;
            });
    }

    @PostMapping(value = "/databases/{dbId}/benchmarks/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Mono<Map<String, Object>> uploadBenchmark(
        @PathVariable("dbId") String dbId,
        @RequestParam("file") MultipartFile file,
        @RequestParam("name") String name,
        @RequestParam(name = "description", required = false, defaultValue = "") String description,
        @RequestHeader(name = "x-user-id", required = false) String userIdHeader
    ) {
        if (file.isEmpty()) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "file is required"));
        }
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "benchmark.jsonl";
        if (!filename.toLowerCase().endsWith(".jsonl")) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "only .jsonl file is supported"));
        }

        return Mono.fromCallable(() -> {
            String createdBy = normalizeUserId(userIdHeader, null);
            String taskId = asyncTaskService.startUploadTask(
                dbId,
                file.getBytes(),
                filename,
                name,
                description,
                createdBy
            );

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("task_id", taskId);

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("message", "success");
            response.put("data", data);
            return response;
        });
    }

    @PostMapping("/databases/{dbId}/benchmarks/generate")
    public Mono<Map<String, Object>> generateBenchmark(
        @PathVariable("dbId") String dbId,
        @RequestBody(required = false) Map<String, Object> params,
        @RequestHeader(name = "x-user-id", required = false) String userIdHeader
    ) {
        String createdBy = normalizeUserId(userIdHeader, null);
        String taskId = asyncTaskService.startGenerateTask(dbId, params, createdBy);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("task_id", taskId);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "success");
        response.put("data", data);
        return Mono.just(response);
    }

    @GetMapping("/databases/{dbId}/results/{taskId}")
    public Mono<Map<String, Object>> getTaskResult(
        @PathVariable("dbId") String dbId,
        @PathVariable("taskId") String taskId
    ) {
        TaskStatus task = asyncTaskService.getTask(dbId, taskId);
        if (task == null) {
            return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "task not found"));
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("task_id", task.getTaskId());
        data.put("db_id", task.getDbId());
        data.put("task_type", task.getTaskType());
        data.put("status", task.getStatus());
        data.put("progress", task.getProgress());
        data.put("message", task.getMessage());
        data.put("result", task.getResult());
        data.put("error", task.getError());
        data.put("created_at", task.getCreatedAt());
        data.put("updated_at", task.getUpdatedAt());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "success");
        response.put("data", data);
        return Mono.just(response);
    }

    @DeleteMapping("/databases/{dbId}/results/{taskId}")
    public Mono<Map<String, Object>> deleteTaskResult(
        @PathVariable("dbId") String dbId,
        @PathVariable("taskId") String taskId
    ) {
        boolean deleted = asyncTaskService.deleteTask(dbId, taskId);
        if (!deleted) {
            return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "task not found"));
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("message", "success");
        response.put("data", null);
        return Mono.just(response);
    }

    private Map<String, Object> toBenchmarkResponse(TestCase testCase) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("benchmark_id", testCase.getTestCaseId() != null ? testCase.getTestCaseId().toString() : null);
        result.put("db_id", testCase.getCategory());
        result.put("name", testCase.getName());
        result.put("description", testCase.getDescription());
        result.put("difficulty", testCase.getDifficulty() != null ? testCase.getDifficulty().name().toLowerCase() : null);
        result.put("enabled", testCase.getEnabled());
        result.put("created_at", testCase.getCreatedAt());
        return result;
    }

    private String normalizeUserId(String headerUserId, String bodyUserId) {
        if (headerUserId != null && !headerUserId.isBlank()) {
            return headerUserId;
        }
        if (bodyUserId != null && !bodyUserId.isBlank()) {
            return bodyUserId;
        }
        return "system";
    }

    private String buildExecutionContext(String dbId, UUID benchmarkId) {
        try {
            Map<String, Object> ctx = new LinkedHashMap<>();
            ctx.put("dbId", dbId);
            ctx.put("benchmarkId", benchmarkId != null ? benchmarkId.toString() : null);
            return objectMapper.writeValueAsString(ctx);
        } catch (Exception ex) {
            return "{\"dbId\":\"" + dbId + "\"}";
        }
    }

    private boolean containsDbId(String executionContext, String dbId) {
        if (executionContext == null || executionContext.isBlank()) {
            return false;
        }
        String token = "\"dbId\":\"" + dbId + "\"";
        return executionContext.contains(token);
    }

    @Data
    public static class RunRequest {
        private UUID benchmarkId;
        private List<UUID> benchmarkIds = new ArrayList<>();
        private String userId;
    }
}
