package com.yuxi.agentservice.tools;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.agentservice.config.ReporterContextProperties;
import com.yuxi.agentservice.tools.sql.SqlSecurityChecker;

import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SqlReportTool {

    private static final int MIN_TIMEOUT_SECONDS = 1;
    private static final int DEFAULT_TIMEOUT_SECONDS = 60;
    private static final int MIN_ROWS = 1;
    private static final int DEFAULT_MAX_ROWS = 200;

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final ReporterContextProperties reporterContextProperties;

    @Tool("Execute read-only SQL query for reporting. Only SELECT/SHOW/DESCRIBE/EXPLAIN/WITH statements are allowed.")
    public String mysqlQuery(
            @P("Read-only SQL query") String sql,
            @P("Query timeout in seconds, range 1-600") Integer timeoutSeconds,
            @P("Maximum rows to return, range 1-1000") Integer maxRows) {

        if (!SqlSecurityChecker.validateSql(sql)) {
            return "SQL statement is not allowed. Only read-only queries are accepted.";
        }

        int maxTimeoutSeconds = maxTimeoutSeconds();
        int effectiveTimeout = timeoutSeconds == null
            ? normalizeTimeout(defaultTimeoutSeconds(), maxTimeoutSeconds)
            : timeoutSeconds;
        if (!SqlSecurityChecker.validateTimeout(effectiveTimeout, MIN_TIMEOUT_SECONDS, maxTimeoutSeconds)) {
            return "timeoutSeconds must be between 1 and 600.";
        }

        int maxRowsHardLimit = maxRowsHardLimit();
        int effectiveMaxRows = maxRows == null
            ? normalizeMaxRows(defaultMaxRows(), maxRowsHardLimit)
            : maxRows;
        if (!SqlSecurityChecker.validateMaxRows(effectiveMaxRows, MIN_ROWS, maxRowsHardLimit)) {
            return "maxRows must be between 1 and 1000.";
        }

        String limitedSql = SqlSecurityChecker.enforceLimit(sql, effectiveMaxRows);

        try {
            List<Map<String, Object>> rows = executeWithTimeout(
                () -> jdbcTemplate.queryForList(limitedSql),
                Duration.ofSeconds(effectiveTimeout)
            );

            if (rows == null || rows.isEmpty()) {
                return "Query executed successfully, but no rows returned.";
            }

            boolean truncated = rows.size() > effectiveMaxRows;
            List<Map<String, Object>> visibleRows = truncated ? rows.subList(0, effectiveMaxRows) : rows;

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("rowCount", visibleRows.size());
            payload.put("truncated", truncated);
            payload.put("maxRows", effectiveMaxRows);
            payload.put("rows", visibleRows);
            return toJson(payload);
        } catch (TimeoutException timeoutException) {
            log.warn("SQL query timeout after {} seconds", effectiveTimeout);
            return "SQL query timeout after " + effectiveTimeout + " seconds.";
        } catch (Exception exception) {
            log.error("SQL query failed", exception);
            return "SQL query execution failed: " + exception.getMessage();
        }
    }

    @Tool("List available database tables for reporting.")
    public String mysqlListTables() {
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables "
                    + "WHERE table_schema = current_schema() ORDER BY table_name"
            );
            if (rows.isEmpty()) {
                return "No tables found in current schema.";
            }
            return toJson(Map.of("tables", rows));
        } catch (Exception exception) {
            log.error("List tables failed", exception);
            return "Failed to list tables: " + exception.getMessage();
        }
    }

    @Tool("Describe table schema for SQL generation.")
    public String mysqlDescribeTable(@P("Table name") String tableName) {
        if (!SqlSecurityChecker.validateTableName(tableName)) {
            return "Invalid table name.";
        }
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT column_name, data_type, is_nullable, column_default "
                    + "FROM information_schema.columns "
                    + "WHERE table_schema = current_schema() AND table_name = ? "
                    + "ORDER BY ordinal_position",
                tableName
            );
            if (rows.isEmpty()) {
                return "Table not found or has no columns: " + tableName;
            }
            return toJson(Map.of("table", tableName, "columns", rows));
        } catch (Exception exception) {
            log.error("Describe table failed: {}", tableName, exception);
            return "Failed to describe table: " + exception.getMessage();
        }
    }

    public Map<String, Object> getMetadata() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("id", "sql_report_query");
        metadata.put("name", "sql_report_query");
        metadata.put("description", "Execute read-only SQL queries with timeout and row limits");
        metadata.put("parameters", Map.of(
            "sql", "Read-only SQL query",
            "timeoutSeconds", "Timeout in seconds (1-600)",
            "maxRows", "Max rows to return (1-1000)"
        ));
        return metadata;
    }

    public Map<String, Object> query(String sql, Integer timeoutSeconds, Integer maxRows) {
        Map<String, Object> result = new HashMap<>();
        result.put("sql", sql);
        result.put("timeoutSeconds", timeoutSeconds);
        result.put("maxRows", maxRows);
        result.put("output", mysqlQuery(sql, timeoutSeconds, maxRows));
        return result;
    }

    private int normalizeTimeout(int timeout, int maxTimeoutSeconds) {
        if (timeout < MIN_TIMEOUT_SECONDS) {
            return DEFAULT_TIMEOUT_SECONDS;
        }
        if (timeout > maxTimeoutSeconds) {
            return maxTimeoutSeconds;
        }
        return timeout;
    }

    private int normalizeMaxRows(int maxRows, int maxRowsHardLimit) {
        if (maxRows < MIN_ROWS) {
            return DEFAULT_MAX_ROWS;
        }
        if (maxRows > maxRowsHardLimit) {
            return maxRowsHardLimit;
        }
        return maxRows;
    }

    private int defaultTimeoutSeconds() {
        ReporterContextProperties.SqlConstraintProperties sql = reporterContextProperties.getSql();
        return sql == null ? DEFAULT_TIMEOUT_SECONDS : sql.getDefaultTimeoutSeconds();
    }

    private int defaultMaxRows() {
        ReporterContextProperties.SqlConstraintProperties sql = reporterContextProperties.getSql();
        return sql == null ? DEFAULT_MAX_ROWS : sql.getDefaultMaxRows();
    }

    private int maxTimeoutSeconds() {
        ReporterContextProperties.SqlConstraintProperties sql = reporterContextProperties.getSql();
        return sql == null ? 600 : sql.getMaxTimeoutSeconds();
    }

    private int maxRowsHardLimit() {
        ReporterContextProperties.SqlConstraintProperties sql = reporterContextProperties.getSql();
        return sql == null ? 1000 : sql.getMaxRowsHardLimit();
    }

    private <T> T executeWithTimeout(TaskSupplier<T> supplier, Duration timeout) throws Exception {
        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
        try {
            CompletableFuture<T> future = CompletableFuture.supplyAsync(() -> {
                try {
                    return supplier.get();
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }, executor);

            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException timeoutException) {
            throw timeoutException;
        } catch (ExecutionException executionException) {
            Throwable cause = executionException.getCause();
            if (cause instanceof RuntimeException runtime && runtime.getCause() instanceof Exception checked) {
                throw checked;
            }
            if (cause instanceof Exception checked) {
                throw checked;
            }
            throw new RuntimeException(cause);
        } catch (RuntimeException runtimeException) {
            Throwable cause = runtimeException.getCause();
            if (cause instanceof Exception checked) {
                throw checked;
            }
            throw runtimeException;
        } finally {
            executor.shutdownNow();
        }
    }

    private String toJson(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException jsonException) {
            return String.valueOf(payload);
        }
    }

    @FunctionalInterface
    private interface TaskSupplier<T> {
        T get() throws Exception;
    }
}
