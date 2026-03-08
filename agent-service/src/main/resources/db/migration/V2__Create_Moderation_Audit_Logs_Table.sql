-- Moderation Audit Logs Schema
-- Create table for moderation event audit logging

CREATE TABLE IF NOT EXISTS moderation_audit_logs (
    log_id VARCHAR(255) PRIMARY KEY,
    session_id VARCHAR(255) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    agent_id VARCHAR(255) NOT NULL,
    content_type VARCHAR(50) NOT NULL,
    content_hash VARCHAR(255),
    safe BOOLEAN NOT NULL,
    violation_types TEXT,
    violation_categories TEXT,
    detected_by VARCHAR(255),
    action VARCHAR(50) NOT NULL,
    confidence DOUBLE PRECISION,
    timestamp BIGINT NOT NULL,
    metadata TEXT
);

-- Indexes for efficient querying
CREATE INDEX IF NOT EXISTS idx_moderation_audit_logs_session_id ON moderation_audit_logs(session_id);
CREATE INDEX IF NOT EXISTS idx_moderation_audit_logs_user_id ON moderation_audit_logs(user_id);
CREATE INDEX IF NOT EXISTS idx_moderation_audit_logs_timestamp ON moderation_audit_logs(timestamp);
CREATE INDEX IF NOT EXISTS idx_moderation_audit_logs_safe ON moderation_audit_logs(safe);

-- Comments
COMMENT ON TABLE moderation_audit_logs IS 'Audit logs for content moderation events';
COMMENT ON COLUMN moderation_audit_logs.log_id IS 'Unique log identifier';
COMMENT ON COLUMN moderation_audit_logs.session_id IS 'Session identifier';
COMMENT ON COLUMN moderation_audit_logs.user_id IS 'User identifier';
COMMENT ON COLUMN moderation_audit_logs.agent_id IS 'Agent identifier';
COMMENT ON COLUMN moderation_audit_logs.content_type IS 'Type of content (user_input, agent_output)';
COMMENT ON COLUMN moderation_audit_logs.content_hash IS 'SHA-256 hash of content (for privacy)';
COMMENT ON COLUMN moderation_audit_logs.safe IS 'Whether content was deemed safe';
COMMENT ON COLUMN moderation_audit_logs.violation_types IS 'Comma-separated violation types';
COMMENT ON COLUMN moderation_audit_logs.violation_categories IS 'Comma-separated violation categories';
COMMENT ON COLUMN moderation_audit_logs.detected_by IS 'Guard that detected violations';
COMMENT ON COLUMN moderation_audit_logs.action IS 'Action taken (allowed, blocked, flagged)';
COMMENT ON COLUMN moderation_audit_logs.confidence IS 'Confidence score (0.0-1.0)';
COMMENT ON COLUMN moderation_audit_logs.timestamp IS 'Event timestamp (milliseconds)';
COMMENT ON COLUMN moderation_audit_logs.metadata IS 'Additional metadata (JSON)';
