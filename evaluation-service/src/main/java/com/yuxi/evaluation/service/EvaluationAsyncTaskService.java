package com.yuxi.evaluation.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.evaluation.domain.TestCase;
import com.yuxi.evaluation.repository.TestCaseRepository;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Service
@RequiredArgsConstructor
public class EvaluationAsyncTaskService {

    private final TestCaseRepository testCaseRepository;
    private final ObjectMapper objectMapper;

    private final ConcurrentMap<String, TaskStatus> tasks = new ConcurrentHashMap<>();

    public String startUploadTask(
        String dbId,
        byte[] fileContent,
        String filename,
        String name,
        String description,
        String createdBy
    ) {
        TaskStatus task = createTask("upload_benchmark", dbId);
        runUpload(task, fileContent, filename, name, description, createdBy);
        return task.getTaskId();
    }

    public String startGenerateTask(String dbId, Map<String, Object> params, String createdBy) {
        TaskStatus task = createTask("generate_benchmark", dbId);
        runGenerate(task, params, createdBy);
        return task.getTaskId();
    }

    public TaskStatus getTask(String taskId) {
        return tasks.get(taskId);
    }

    public TaskStatus getTask(String dbId, String taskId) {
        TaskStatus task = tasks.get(taskId);
        if (task == null) {
            return null;
        }
        return dbId.equals(task.getDbId()) ? task : null;
    }

    public boolean deleteTask(String dbId, String taskId) {
        TaskStatus task = getTask(dbId, taskId);
        if (task == null) {
            return false;
        }
        return tasks.remove(taskId) != null;
    }

    private TaskStatus createTask(String taskType, String dbId) {
        TaskStatus task = new TaskStatus();
        task.setTaskId(UUID.randomUUID().toString());
        task.setTaskType(taskType);
        task.setDbId(dbId);
        task.setStatus("pending");
        task.setProgress(0);
        task.setMessage("task created");
        task.setCreatedAt(LocalDateTime.now());
        task.setUpdatedAt(LocalDateTime.now());
        tasks.put(task.getTaskId(), task);
        return task;
    }

    private void runUpload(
        TaskStatus task,
        byte[] fileContent,
        String filename,
        String name,
        String description,
        String createdBy
    ) {
        task.setStatus("running");
        task.setProgress(5);
        task.setMessage("upload task started");
        task.setUpdatedAt(LocalDateTime.now());

        Mono.fromRunnable(() -> {
            try {
                String content = new String(fileContent, StandardCharsets.UTF_8);
                String[] lines = content.split("\\r?\\n");

                List<TestCase> cases = new ArrayList<>();
                int validCount = 0;
                int total = 0;

                for (String line : lines) {
                    if (line == null || line.isBlank()) {
                        continue;
                    }
                    total++;
                    Map<String, Object> entry = objectMapper.readValue(line, new TypeReference<Map<String, Object>>() {});

                    String input = asString(entry.get("input"));
                    if (input == null || input.isBlank()) {
                        input = asString(entry.get("question"));
                    }
                    String expected = asString(entry.get("expected_output"));
                    if (expected == null || expected.isBlank()) {
                        expected = asString(entry.get("answer"));
                    }
                    if (input == null || input.isBlank() || expected == null || expected.isBlank()) {
                        continue;
                    }

                    TestCase testCase = TestCase.builder()
                        .testCaseId(UUID.randomUUID())
                        .name((name == null || name.isBlank() ? "benchmark" : name) + "-" + (validCount + 1))
                        .description(description)
                        .inputText(input)
                        .expectedOutput(expected)
                        .category(task.getDbId())
                        .agentId(asString(entry.get("agent_id")))
                        .createdBy(createdBy)
                        .createdAt(LocalDateTime.now())
                        .enabled(true)
                        .difficulty(TestCase.Difficulty.MEDIUM)
                        .build();

                    cases.add(testCase);
                    validCount++;
                    task.setProgress(Math.min(90, 5 + Math.max(1, validCount)));
                    task.setUpdatedAt(LocalDateTime.now());
                }

                if (cases.isEmpty()) {
                    throw new IllegalArgumentException("no valid jsonl entries parsed from file: " + filename);
                }

                testCaseRepository.saveAll(cases).collectList().block();

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("db_id", task.getDbId());
                result.put("filename", filename);
                result.put("name", name);
                result.put("total_lines", total);
                result.put("created_benchmarks", cases.size());

                task.setStatus("completed");
                task.setProgress(100);
                task.setMessage("upload completed");
                task.setResult(result);
                task.setUpdatedAt(LocalDateTime.now());
            } catch (Exception ex) {
                task.setStatus("failed");
                task.setMessage("upload failed");
                task.setError(ex.getMessage());
                task.setUpdatedAt(LocalDateTime.now());
            }
        }).subscribeOn(Schedulers.boundedElastic()).subscribe();
    }

    private void runGenerate(TaskStatus task, Map<String, Object> params, String createdBy) {
        task.setStatus("running");
        task.setProgress(5);
        task.setMessage("generate task started");
        task.setUpdatedAt(LocalDateTime.now());

        Mono.fromRunnable(() -> {
            try {
                int count = 10;
                if (params != null && params.get("count") != null) {
                    Object raw = params.get("count");
                    if (raw instanceof Number number) {
                        count = number.intValue();
                    } else {
                        count = Integer.parseInt(String.valueOf(raw));
                    }
                }
                if (count < 1) {
                    count = 1;
                }
                if (count > 200) {
                    count = 200;
                }

                String prefix = params != null && params.get("name_prefix") != null
                    ? String.valueOf(params.get("name_prefix"))
                    : "generated-benchmark";

                List<TestCase> cases = new ArrayList<>();
                for (int i = 1; i <= count; i++) {
                    TestCase testCase = TestCase.builder()
                        .testCaseId(UUID.randomUUID())
                        .name(prefix + "-" + i)
                        .description("auto generated benchmark")
                        .inputText("Generated question #" + i + " for db " + task.getDbId())
                        .expectedOutput("Generated expected answer #" + i)
                        .category(task.getDbId())
                        .createdBy(createdBy)
                        .createdAt(LocalDateTime.now())
                        .enabled(true)
                        .difficulty(TestCase.Difficulty.MEDIUM)
                        .build();
                    cases.add(testCase);
                    int progress = 5 + (int) Math.floor((double) i / count * 85);
                    task.setProgress(Math.min(progress, 90));
                    task.setUpdatedAt(LocalDateTime.now());
                }

                testCaseRepository.saveAll(cases).collectList().block();

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("db_id", task.getDbId());
                result.put("generated_benchmarks", cases.size());
                result.put("params", params != null ? params : Map.of());

                task.setStatus("completed");
                task.setProgress(100);
                task.setMessage("generate completed");
                task.setResult(result);
                task.setUpdatedAt(LocalDateTime.now());
            } catch (Exception ex) {
                task.setStatus("failed");
                task.setMessage("generate failed");
                task.setError(ex.getMessage());
                task.setUpdatedAt(LocalDateTime.now());
            }
        }).subscribeOn(Schedulers.boundedElastic()).subscribe();
    }

    private String asString(Object value) {
        if (value == null) {
            return null;
        }
        return String.valueOf(value);
    }

    @Data
    public static class TaskStatus {
        private String taskId;
        private String taskType;
        private String dbId;
        private String status;
        private Integer progress;
        private String message;
        private Map<String, Object> result;
        private String error;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
