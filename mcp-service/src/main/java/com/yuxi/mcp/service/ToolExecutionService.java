package com.yuxi.mcp.service;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.mcp.domain.MCPTool;
import com.yuxi.mcp.domain.MCPToolExecution;
import com.yuxi.mcp.repository.MCPToolExecutionRepository;
import com.yuxi.mcp.repository.MCPToolRepository;

import io.r2dbc.postgresql.codec.Json;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Tool Execution Service
 * Handles MCP tool invocation and execution
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ToolExecutionService {
    
    private final MCPToolRepository toolRepository;
    private final MCPToolExecutionRepository executionRepository;
    private final ObjectMapper objectMapper;
    private final WebClient.Builder webClientBuilder;

    @Value("${mcp.file.allowed-paths:/tmp,/app/data}")
    private String allowedPathsConfig;

    @Value("${mcp.http.allowed-domains:}")
    private String allowedDomainsConfig;

    @Value("${mcp.http.timeout-seconds:10}")
    private int httpTimeoutSeconds;

    @Value("${knowledge.service.url:http://knowledge-service:8084}")
    private String knowledgeServiceUrl;
    
    /**
     * Execute a tool by name
     */
    public Mono<MCPToolExecution> executeTool(String toolName, Map<String, Object> input, String sessionId) {
        return toolRepository.findByName(toolName)
            .switchIfEmpty(Mono.error(new IllegalArgumentException("Tool not found: " + toolName)))
            .filter(tool -> tool.getEnabled())
            .switchIfEmpty(Mono.error(new IllegalStateException("Tool is disabled: " + toolName)))
            .flatMap(tool -> executeWithTracking(tool, input, sessionId));
    }
    
    /**
     * Execute tool with execution tracking
     */
    private Mono<MCPToolExecution> executeWithTracking(MCPTool tool, Map<String, Object> input, String sessionId) {
        // Create execution record
        MCPToolExecution execution = MCPToolExecution.builder()
            .toolId(tool.getToolId())
            .sessionId(sessionId)
            .inputData(serializeJson(input))
            .status("PENDING")
            .createdAt(LocalDateTime.now())
            .startedAt(LocalDateTime.now())
            .retryCount(0)
            .build();
        
        return executionRepository.save(execution)
            .flatMap(savedExecution -> {
                // Update status to RUNNING
                savedExecution.setStatus("RUNNING");
                return executionRepository.save(savedExecution)
                    .flatMap(runningExecution -> 
                        executeToolLogic(tool, input)
                            .timeout(Duration.ofSeconds(tool.getTimeoutSeconds() != null ? tool.getTimeoutSeconds() : 60))
                            .flatMap(result -> completeExecution(runningExecution, result))
                            .onErrorResume(error -> failExecution(runningExecution, error))
                    );
            });
    }
    
    /**
     * Execute tool logic based on tool type
     */
    private Mono<Map<String, Object>> executeToolLogic(MCPTool tool, Map<String, Object> input) {
        log.info("Executing tool: {} with input: {}", tool.getName(), input);
        
        // Built-in tools
        return switch (tool.getName()) {
            case "calculator" -> executeCalculator(input);
            case "search" -> executeSearch(input);
            case "file_read" -> executeFileRead(input);
            case "http_request" -> executeHttpRequest(input);
            default -> executeCustomTool(tool, input);
        };
    }
    
    /**
     * Execute calculator tool
     */
    private Mono<Map<String, Object>> executeCalculator(Map<String, Object> input) {
        String expression = String.valueOf(input.getOrDefault("expression", "")).trim();
        if (expression.isBlank()) {
            return Mono.error(new IllegalArgumentException("expression parameter is required"));
        }
        
        try {
            double result = evaluateExpression(expression);
            
            Map<String, Object> output = new HashMap<>();
            output.put("result", result);
            output.put("expression", expression);
            
            return Mono.just(output);
        } catch (Exception e) {
            return Mono.error(new RuntimeException("Failed to evaluate expression: " + e.getMessage()));
        }
    }
    
    /**
     * Execute search tool — calls the Knowledge Service REST API for retrieval.
     */
    private Mono<Map<String, Object>> executeSearch(Map<String, Object> input) {
        String query = (String) input.get("query");
        Integer limit = (Integer) input.getOrDefault("limit", 10);
        String dbId = input.containsKey("dbId") ? String.valueOf(input.get("dbId")) : null;

        WebClient client = webClientBuilder.baseUrl(knowledgeServiceUrl).build();
        WebClient.RequestHeadersUriSpec<?> spec = client.get();
        WebClient.RequestHeadersSpec<?> requestSpec = spec.uri(uriBuilder -> {
            uriBuilder.path("/api/knowledge/search").queryParam("query", query).queryParam("size", limit);
            if (dbId != null) uriBuilder.queryParam("dbId", dbId);
            return uriBuilder.build();
        });

        return requestSpec.retrieve()
            .bodyToMono(Map.class)
            .timeout(Duration.ofSeconds(httpTimeoutSeconds))
            .map(response -> {
                Map<String, Object> output = new HashMap<>();
                output.put("query", query);
                output.put("results", response.getOrDefault("data", List.of()));
                Object total = response.get("total");
                output.put("total", total != null ? total : 0);
                return output;
            })
            .onErrorResume(e -> {
                log.error("Knowledge service search failed: {}", e.getMessage());
                Map<String, Object> fallback = new HashMap<>();
                fallback.put("query", query);
                fallback.put("results", List.of());
                fallback.put("total", 0);
                fallback.put("error", e.getMessage());
                return Mono.just(fallback);
            });
    }
    
    /**
     * Execute file read tool with path-traversal protection.
     * Only files under the configured whitelist directories are accessible.
     */
    private Mono<Map<String, Object>> executeFileRead(Map<String, Object> input) {
        String rawPath = (String) input.get("path");
        if (rawPath == null || rawPath.isBlank()) {
            return Mono.error(new IllegalArgumentException("path parameter is required"));
        }

        return Mono.fromCallable(() -> {
            Path requested = Paths.get(rawPath).normalize().toAbsolutePath();

            // Resolve allowed roots from config
            List<String> allowed = Arrays.stream(allowedPathsConfig.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();

            boolean permitted = allowed.stream().anyMatch(root -> {
                Path allowedRoot = Paths.get(root).normalize().toAbsolutePath();
                return requested.startsWith(allowedRoot);
            });

            if (!permitted) {
                throw new SecurityException("Access denied: path is outside allowed directories: " + requested);
            }
            if (!Files.exists(requested) || !Files.isRegularFile(requested)) {
                throw new java.io.FileNotFoundException("File not found: " + requested);
            }
            // Limit to 1 MB
            long size = Files.size(requested);
            if (size > 1024 * 1024) {
                throw new IllegalStateException("File too large (>1 MB): " + size + " bytes");
            }

            String content = Files.readString(requested);
            Map<String, Object> output = new HashMap<>();
            output.put("path", requested.toString());
            output.put("content", content);
            output.put("sizeBytes", size);
            return output;
        }).onErrorMap(SecurityException.class, e -> new RuntimeException("Forbidden: " + e.getMessage(), e));
    }
    
    /**
     * Execute HTTP request tool with domain whitelist, timeout, and response size limit.
     */
    private Mono<Map<String, Object>> executeHttpRequest(Map<String, Object> input) {
        String url = (String) input.get("url");
        String method = ((String) input.getOrDefault("method", "GET")).toUpperCase();
        if (url == null || url.isBlank()) {
            return Mono.error(new IllegalArgumentException("url parameter is required"));
        }

        // Domain whitelist check
        if (!allowedDomainsConfig.isBlank()) {
            Set<String> allowedDomains = Set.of(allowedDomainsConfig.split(","));
            try {
                URI uri = URI.create(url);
                String host = uri.getHost();
                boolean allowed = allowedDomains.stream()
                    .anyMatch(d -> host != null && (host.equals(d.trim()) || host.endsWith("." + d.trim())));
                if (!allowed) {
                    return Mono.error(new SecurityException("Domain not in whitelist: " + host));
                }
            } catch (Exception e) {
                return Mono.error(new IllegalArgumentException("Invalid URL: " + url));
            }
        }

        WebClient client = webClientBuilder.build();
        HttpMethod httpMethod;
        try {
            httpMethod = HttpMethod.valueOf(method);
        } catch (Exception e) {
            return Mono.error(new IllegalArgumentException("Unsupported HTTP method: " + method));
        }

        WebClient.RequestBodySpec requestBuilder = client.method(httpMethod).uri(url);
        Object headers = input.get("headers");
        if (headers instanceof Map<?, ?> headerMap) {
            for (Map.Entry<?, ?> entry : headerMap.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    requestBuilder.header(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
                }
            }
        }

        WebClient.RequestHeadersSpec<?> requestSpec;
        if (httpMethod == HttpMethod.POST || httpMethod == HttpMethod.PUT || httpMethod == HttpMethod.PATCH) {
            requestSpec = requestBuilder.bodyValue(input.getOrDefault("body", ""));
        } else {
            requestSpec = requestBuilder;
        }

        return requestSpec.retrieve()
            .toEntity(String.class)
            .timeout(Duration.ofSeconds(httpTimeoutSeconds))
            .map(response -> {
                String body = response.getBody();
                // Limit response body to 512 KB
                if (body != null && body.length() > 512 * 1024) {
                    body = body.substring(0, 512 * 1024) + "...[truncated]";
                }
                Map<String, Object> output = new HashMap<>();
                output.put("status", response.getStatusCode().value());
                output.put("body", body);
                output.put("url", url);
                return output;
            })
            .onErrorMap(SecurityException.class, e -> new RuntimeException("Forbidden: " + e.getMessage(), e));
    }
    
    /**
     * Execute custom tool (plugin).
     * Supports a minimal safe HTTP adapter path for externally configured custom tools.
     */
    private Mono<Map<String, Object>> executeCustomTool(MCPTool tool, Map<String, Object> input) {
        Map<String, Object> safeInput = input != null ? new HashMap<>(input) : new HashMap<>();

        CustomHttpExecutionConfig config = resolveCustomHttpExecutionConfig(tool);
        if (config != null && config.url() != null && !config.url().isBlank()) {
            safeInput.putIfAbsent("url", config.url());
            safeInput.putIfAbsent("method", config.method());
            if (config.headers() != null && !config.headers().isEmpty()) {
                safeInput.putIfAbsent("headers", config.headers());
            }
            return executeHttpRequest(safeInput)
                .map(result -> {
                    result.put("toolName", tool.getName());
                    result.put("executionType", "custom_http_adapter");
                    return result;
                });
        }

        if (safeInput.containsKey("url")) {
            return executeHttpRequest(safeInput)
                .map(result -> {
                    result.put("toolName", tool.getName());
                    result.put("executionType", "custom_http_adapter");
                    return result;
                });
        }

        if (safeInput.containsKey("expression")) {
            return executeCalculator(safeInput)
                .map(result -> {
                    result.put("toolName", tool.getName());
                    result.put("executionType", "custom_calculator_fallback");
                    return result;
                });
        }

        log.warn("Custom tool execution config missing: toolName={}, provider={}", tool.getName(), tool.getProvider());
        return Mono.error(new UnsupportedOperationException(
            "Custom tool '" + tool.getName() + "' is missing executable config. " +
            "Provide x-execution http config in inputSchema or pass url/method in request input."));
    }
    
    /**
     * Complete execution with result
     */
    private Mono<MCPToolExecution> completeExecution(MCPToolExecution execution, Map<String, Object> result) {
        execution.setStatus("COMPLETED");
        execution.setOutputData(serializeJson(result));
        execution.setCompletedAt(LocalDateTime.now());
        execution.setExecutionTimeMs(
            Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMillis()
        );
        
        return executionRepository.save(execution)
            .doOnSuccess(exec -> updateToolUsage(exec.getToolId()));
    }
    
    /**
     * Fail execution with error
     */
    private Mono<MCPToolExecution> failExecution(MCPToolExecution execution, Throwable error) {
        execution.setStatus("FAILED");
        execution.setErrorMessage(error.getMessage());
        execution.setErrorStackTrace(getStackTrace(error));
        execution.setCompletedAt(LocalDateTime.now());
        execution.setExecutionTimeMs(
            Duration.between(execution.getStartedAt(), execution.getCompletedAt()).toMillis()
        );
        
        return executionRepository.save(execution);
    }
    
    /**
     * Update tool usage statistics
     */
    private void updateToolUsage(UUID toolId) {
        toolRepository.findById(toolId)
            .flatMap(tool -> {
                tool.setUsageCount((tool.getUsageCount() != null ? tool.getUsageCount() : 0) + 1);
                tool.setLastUsedAt(LocalDateTime.now());
                return toolRepository.save(tool);
            })
            .subscribe();
    }
    
    /**
     * Get execution by ID
     */
    public Mono<MCPToolExecution> getExecution(UUID executionId) {
        return executionRepository.findById(executionId);
    }
    
    /**
     * List executions for a session
     */
    public Flux<MCPToolExecution> listExecutions(String sessionId) {
        return executionRepository.findBySessionId(sessionId);
    }
    
    // Helper methods
    
    private Json serializeJson(Object obj) {
        try {
            return Json.of(objectMapper.writeValueAsString(obj));
        } catch (Exception e) {
            return Json.of("{}");
        }
    }
    
    private String getStackTrace(Throwable error) {
        java.io.StringWriter sw = new java.io.StringWriter();
        error.printStackTrace(new java.io.PrintWriter(sw));
        return sw.toString();
    }
    
    private double evaluateExpression(String expression) {
        return new ExpressionParser(expression).parse();
    }

    @SuppressWarnings("unchecked")
    private CustomHttpExecutionConfig resolveCustomHttpExecutionConfig(MCPTool tool) {
        if (tool == null || tool.getInputSchema() == null || tool.getInputSchema().isBlank()) {
            return null;
        }
        try {
            Map<String, Object> schema = objectMapper.readValue(tool.getInputSchema(), Map.class);
            Object rawExecution = schema.get("x-execution");
            if (!(rawExecution instanceof Map<?, ?> executionMap)) {
                rawExecution = schema.get("xExecution");
            }
            if (!(rawExecution instanceof Map<?, ?> executionMap)) {
                return null;
            }

            String type = asString(executionMap.get("type"));
            if (type == null || !"http".equalsIgnoreCase(type.trim())) {
                return null;
            }

            String url = asString(executionMap.get("url"));
            String method = asString(executionMap.get("method"));
            if (method == null || method.isBlank()) {
                method = "POST";
            }

            Map<String, Object> headers = null;
            Object rawHeaders = executionMap.get("headers");
            if (rawHeaders instanceof Map<?, ?> headerMap && !headerMap.isEmpty()) {
                headers = new HashMap<>();
                for (Map.Entry<?, ?> entry : headerMap.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        headers.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
                    }
                }
            }
            return new CustomHttpExecutionConfig(url, method.toUpperCase(), headers);
        } catch (Exception e) {
            log.warn("Failed to parse custom tool inputSchema for tool {}: {}", tool.getName(), e.getMessage());
            return null;
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private record CustomHttpExecutionConfig(String url, String method, Map<String, Object> headers) {
    }

    private static class ExpressionParser {
        private final String expr;
        private int position;

        private ExpressionParser(String expression) {
            this.expr = expression;
            this.position = 0;
        }

        private double parse() {
            double value = parseExpression();
            skipWhitespace();
            if (position != expr.length()) {
                throw new IllegalArgumentException("Unexpected token at position " + position);
            }
            return value;
        }

        private double parseExpression() {
            double value = parseTerm();
            while (true) {
                skipWhitespace();
                if (match('+')) {
                    value += parseTerm();
                } else if (match('-')) {
                    value -= parseTerm();
                } else {
                    return value;
                }
            }
        }

        private double parseTerm() {
            double value = parseFactor();
            while (true) {
                skipWhitespace();
                if (match('*')) {
                    value *= parseFactor();
                } else if (match('/')) {
                    double divisor = parseFactor();
                    if (divisor == 0.0d) {
                        throw new IllegalArgumentException("Division by zero");
                    }
                    value /= divisor;
                } else {
                    return value;
                }
            }
        }

        private double parseFactor() {
            skipWhitespace();
            if (match('+')) {
                return parseFactor();
            }
            if (match('-')) {
                return -parseFactor();
            }
            if (match('(')) {
                double value = parseExpression();
                if (!match(')')) {
                    throw new IllegalArgumentException("Missing closing parenthesis at position " + position);
                }
                return value;
            }
            return parseNumber();
        }

        private double parseNumber() {
            skipWhitespace();
            int start = position;
            while (position < expr.length()) {
                char c = expr.charAt(position);
                if ((c >= '0' && c <= '9') || c == '.') {
                    position++;
                } else {
                    break;
                }
            }
            if (start == position) {
                throw new IllegalArgumentException("Expected number at position " + position);
            }
            String number = expr.substring(start, position);
            try {
                return Double.parseDouble(number);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid number: " + number);
            }
        }

        private boolean match(char expected) {
            if (position < expr.length() && expr.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void skipWhitespace() {
            while (position < expr.length() && Character.isWhitespace(expr.charAt(position))) {
                position++;
            }
        }
    }
}
