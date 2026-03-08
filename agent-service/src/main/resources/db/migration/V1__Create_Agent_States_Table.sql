-- Agent State Storage Schema
-- Create table for agent state persistence

CREATE TABLE IF NOT EXISTS agent_states (
    session_id VARCHAR(255) PRIMARY KEY,
    thread_id VARCHAR(255) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    agent_id VARCHAR(255) NOT NULL,
    state_json TEXT NOT NULL,
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL
);

-- Indexes for efficient querying
CREATE INDEX IF NOT EXISTS idx_agent_states_thread_id ON agent_states(thread_id);
CREATE INDEX IF NOT EXISTS idx_agent_states_user_id ON agent_states(user_id);
CREATE INDEX IF NOT EXISTS idx_agent_states_agent_id ON agent_states(agent_id);
CREATE INDEX IF NOT EXISTS idx_agent_states_updated_at ON agent_states(updated_at);

-- Comments
COMMENT ON TABLE agent_states IS 'Persistent storage for agent conversation states';
COMMENT ON COLUMN agent_states.session_id IS 'Unique session identifier';
COMMENT ON COLUMN agent_states.thread_id IS 'Thread identifier for conversation grouping';
COMMENT ON COLUMN agent_states.user_id IS 'User identifier';
COMMENT ON COLUMN agent_states.agent_id IS 'Agent identifier';
COMMENT ON COLUMN agent_states.state_json IS 'Serialized agent state (JSON)';
COMMENT ON COLUMN agent_states.created_at IS 'Creation timestamp (milliseconds)';
COMMENT ON COLUMN agent_states.updated_at IS 'Last update timestamp (milliseconds)';
