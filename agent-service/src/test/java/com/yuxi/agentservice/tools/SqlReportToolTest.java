package com.yuxi.agentservice.tools;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.agentservice.config.ReporterContextProperties;

class SqlReportToolTest {

    private JdbcTemplate jdbcTemplate;
    private SqlReportTool sqlReportTool;
    private ReporterContextProperties reporterContextProperties;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        reporterContextProperties = new ReporterContextProperties();
        sqlReportTool = new SqlReportTool(jdbcTemplate, new ObjectMapper(), reporterContextProperties);
    }

    @Test
    void mysqlQuery_shouldRejectNonReadOnlySql() {
        String output = sqlReportTool.mysqlQuery("UPDATE users SET name='x'", 10, 100);

        assertTrue(output.contains("not allowed"));
        verify(jdbcTemplate, never()).queryForList(anyString());
    }

    @Test
    void mysqlQuery_shouldRejectInvalidTimeoutRange() {
        String output = sqlReportTool.mysqlQuery("SELECT * FROM users", 1000, 100);

        assertTrue(output.contains("timeoutSeconds must be between 1 and 600"));
        verify(jdbcTemplate, never()).queryForList(anyString());
    }

    @Test
    void mysqlQuery_shouldAppendLimitAndReturnJson() {
        when(jdbcTemplate.queryForList("SELECT * FROM users LIMIT 50"))
            .thenReturn(List.of(Map.of("id", 1, "name", "alice")));

        String output = sqlReportTool.mysqlQuery("SELECT * FROM users", 10, 50);

        assertTrue(output.contains("\"rowCount\":1"));
        assertTrue(output.contains("\"rows\""));
        verify(jdbcTemplate, times(1)).queryForList("SELECT * FROM users LIMIT 50");
    }
}
