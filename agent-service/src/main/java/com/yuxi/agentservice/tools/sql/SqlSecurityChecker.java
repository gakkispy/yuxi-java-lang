package com.yuxi.agentservice.tools.sql;

import java.util.Set;
import java.util.regex.Pattern;

public final class SqlSecurityChecker {

    private static final Set<String> ALLOWED_PREFIXES = Set.of("SELECT", "SHOW", "DESCRIBE", "EXPLAIN", "WITH");
    private static final Set<String> DANGEROUS_KEYWORDS = Set.of(
        "DROP", "DELETE", "UPDATE", "INSERT", "CREATE", "ALTER", "TRUNCATE",
        "REPLACE", "LOAD", "GRANT", "REVOKE", "SET", "COMMIT", "ROLLBACK",
        "UNLOCK", "KILL", "SHUTDOWN", "COPY"
    );

    private static final Pattern COMMENT_INLINE = Pattern.compile("--.*$", Pattern.MULTILINE);
    private static final Pattern COMMENT_BLOCK = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern FIRST_WORD = Pattern.compile("^\\s*(\\w+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern HAS_LIMIT = Pattern.compile("\\blimit\\s+\\d+\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern SQL_INJECTION_PATTERN = Pattern.compile(
        "\\bor\\s+1\\s*=\\s*1\\b|\\bunion\\s+select\\b|\\bexec\\s*\\(|\\bxp_cmdshell\\b|"
            + "\\bsleep\\s*\\(|\\bbenchmark\\s*\\(|\\bwaitfor\\s+delay\\b|"
            + ";\\s*drop\\b|;\\s*delete\\b|;\\s*update\\b|;\\s*insert\\b",
        Pattern.CASE_INSENSITIVE
    );

    private SqlSecurityChecker() {
    }

    public static boolean validateSql(String sql) {
        if (sql == null || sql.isBlank()) {
            return false;
        }

        String normalized = stripComments(sql).trim();
        if (normalized.isBlank()) {
            return false;
        }

        String upper = normalized.toUpperCase();
        if (upper.contains(";")) {
            return false;
        }

        boolean allowedPrefix = ALLOWED_PREFIXES.stream().anyMatch(op -> upper.startsWith(op));
        if (!allowedPrefix) {
            return false;
        }

        var matcher = FIRST_WORD.matcher(upper);
        String firstWord = matcher.find() ? matcher.group(1) : "";
        if (DANGEROUS_KEYWORDS.contains(firstWord)) {
            return false;
        }

        if (SQL_INJECTION_PATTERN.matcher(upper).find()) {
            return false;
        }

        return true;
    }

    public static boolean validateTimeout(Integer timeoutSeconds, int min, int max) {
        if (timeoutSeconds == null) {
            return true;
        }
        return timeoutSeconds >= min && timeoutSeconds <= max;
    }

    public static boolean validateMaxRows(Integer maxRows, int min, int max) {
        if (maxRows == null) {
            return true;
        }
        return maxRows >= min && maxRows <= max;
    }

    public static String enforceLimit(String sql, int maxRows) {
        if (sql == null) {
            return "";
        }
        String trimmed = sql.trim();
        String upper = trimmed.toUpperCase();
        boolean limitApplicable = upper.startsWith("SELECT") || upper.startsWith("WITH");
        if (!limitApplicable || HAS_LIMIT.matcher(trimmed).find()) {
            return trimmed;
        }
        return trimmed + " LIMIT " + maxRows;
    }

    public static boolean validateTableName(String tableName) {
        return tableName != null && tableName.matches("^[a-zA-Z_][a-zA-Z0-9_]*$");
    }

    private static String stripComments(String sql) {
        String withoutInline = COMMENT_INLINE.matcher(sql).replaceAll("");
        return COMMENT_BLOCK.matcher(withoutInline).replaceAll("");
    }
}
