package com.yuxi.agentservice.tools.sql;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SqlSecurityCheckerTest {

    @Test
    void validateSql_shouldAllowReadOnlyStatements() {
        assertTrue(SqlSecurityChecker.validateSql("SELECT * FROM users"));
        assertTrue(SqlSecurityChecker.validateSql("WITH cte AS (SELECT 1) SELECT * FROM cte"));
        assertTrue(SqlSecurityChecker.validateSql("SHOW TABLES"));
        assertTrue(SqlSecurityChecker.validateSql("DESCRIBE users"));
    }

    @Test
    void validateSql_shouldRejectDangerousStatements() {
        assertFalse(SqlSecurityChecker.validateSql("UPDATE users SET name='x'"));
        assertFalse(SqlSecurityChecker.validateSql("DELETE FROM users"));
        assertFalse(SqlSecurityChecker.validateSql("SELECT * FROM users; DROP TABLE users"));
        assertFalse(SqlSecurityChecker.validateSql("SELECT * FROM users WHERE id=1 OR 1=1"));
    }

    @Test
    void enforceLimit_shouldAppendLimitForSelectWithoutLimit() {
        String sql = SqlSecurityChecker.enforceLimit("SELECT * FROM orders", 100);
        assertEquals("SELECT * FROM orders LIMIT 100", sql);
    }

    @Test
    void enforceLimit_shouldKeepExistingLimit() {
        String sql = SqlSecurityChecker.enforceLimit("SELECT * FROM orders LIMIT 10", 100);
        assertEquals("SELECT * FROM orders LIMIT 10", sql);
    }
}
