-- MCP Tools Table
CREATE TABLE IF NOT EXISTS mcp_tools (
    tool_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL UNIQUE,
    description TEXT,
    version VARCHAR(50) NOT NULL,
    
    -- Tool definition
    input_schema JSONB NOT NULL,
    output_schema JSONB,
    
    -- Tool metadata
    category VARCHAR(100),
    tags TEXT[],
    provider VARCHAR(255),
    
    -- Execution configuration
    is_async BOOLEAN DEFAULT false,
    timeout_seconds INTEGER DEFAULT 60,
    max_retries INTEGER DEFAULT 3,
    
    -- Status
    enabled BOOLEAN DEFAULT true,
    verified BOOLEAN DEFAULT false,
    
    -- Audit
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_used_at TIMESTAMP,
    usage_count BIGINT DEFAULT 0
);

CREATE INDEX idx_mcp_tools_category ON mcp_tools(category);
CREATE INDEX idx_mcp_tools_enabled ON mcp_tools(enabled);
CREATE INDEX idx_mcp_tools_provider ON mcp_tools(provider);

-- MCP Contexts Table
CREATE TABLE IF NOT EXISTS mcp_contexts (
    context_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id VARCHAR(255) NOT NULL,
    
    -- Context data
    context_type VARCHAR(50) NOT NULL,  -- CONVERSATION, DOCUMENT, AGENT
    context_data JSONB NOT NULL,
    
    -- Metadata
    metadata JSONB,
    tags TEXT[],
    
    -- Size tracking
    size_bytes BIGINT DEFAULT 0,
    message_count INTEGER DEFAULT 0,
    
    -- Status
    is_active BOOLEAN DEFAULT true,
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,
    last_accessed_at TIMESTAMP
);

CREATE INDEX idx_mcp_contexts_session ON mcp_contexts(session_id);
CREATE INDEX idx_mcp_contexts_type ON mcp_contexts(context_type);
CREATE INDEX idx_mcp_contexts_active ON mcp_contexts(is_active);
CREATE INDEX idx_mcp_contexts_expires ON mcp_contexts(expires_at);

-- MCP Resources Table
CREATE TABLE IF NOT EXISTS mcp_resources (
    resource_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    resource_type VARCHAR(50) NOT NULL,  -- FILE, DATABASE, API, MEMORY
    
    -- Resource location
    uri VARCHAR(1000) NOT NULL,
    content_type VARCHAR(100),
    
    -- Resource data
    resource_data JSONB,
    metadata JSONB,
    
    -- Size and access
    size_bytes BIGINT DEFAULT 0,
    access_count BIGINT DEFAULT 0,
    
    -- Permissions
    is_public BOOLEAN DEFAULT false,
    allowed_users TEXT[],
    allowed_operations TEXT[],  -- read, write, execute
    
    -- Status
    is_available BOOLEAN DEFAULT true,
    
    -- Audit
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_accessed_at TIMESTAMP
);

CREATE INDEX idx_mcp_resources_type ON mcp_resources(resource_type);
CREATE INDEX idx_mcp_resources_public ON mcp_resources(is_public);
CREATE INDEX idx_mcp_resources_created_by ON mcp_resources(created_by);

-- MCP Prompts Table
CREATE TABLE IF NOT EXISTS mcp_prompts (
    prompt_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL UNIQUE,
    description TEXT,
    
    -- Prompt content
    template TEXT NOT NULL,
    variables JSONB,
    
    -- Metadata
    category VARCHAR(100),
    tags TEXT[],
    use_case TEXT,
    
    -- Validation
    input_schema JSONB,
    output_format VARCHAR(50),  -- text, json, markdown
    
    -- Usage
    is_active BOOLEAN DEFAULT true,
    usage_count BIGINT DEFAULT 0,
    
    -- Audit
    created_by VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_used_at TIMESTAMP
);

CREATE INDEX idx_mcp_prompts_category ON mcp_prompts(category);
CREATE INDEX idx_mcp_prompts_active ON mcp_prompts(is_active);

-- MCP Tool Executions Table
CREATE TABLE IF NOT EXISTS mcp_tool_executions (
    execution_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tool_id UUID NOT NULL REFERENCES mcp_tools(tool_id),
    session_id VARCHAR(255),
    
    -- Execution details
    input_data JSONB NOT NULL,
    output_data JSONB,
    
    -- Status
    status VARCHAR(50) NOT NULL,  -- PENDING, RUNNING, COMPLETED, FAILED
    error_message TEXT,
    error_stack_trace TEXT,
    
    -- Performance
    execution_time_ms BIGINT,
    retry_count INTEGER DEFAULT 0,
    
    -- Timestamps
    started_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_mcp_executions_tool ON mcp_tool_executions(tool_id);
CREATE INDEX idx_mcp_executions_session ON mcp_tool_executions(session_id);
CREATE INDEX idx_mcp_executions_status ON mcp_tool_executions(status);
CREATE INDEX idx_mcp_executions_created ON mcp_tool_executions(created_at DESC);

-- MCP Sessions Table
CREATE TABLE IF NOT EXISTS mcp_sessions (
    session_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    client_id VARCHAR(255) NOT NULL,
    
    -- Session info
    session_name VARCHAR(255),
    capabilities JSONB,
    
    -- Connection
    connection_type VARCHAR(50),  -- WEBSOCKET, HTTP, GRPC
    client_info JSONB,
    
    -- Status
    is_active BOOLEAN DEFAULT true,
    
    -- Statistics
    message_count BIGINT DEFAULT 0,
    tool_call_count BIGINT DEFAULT 0,
    error_count BIGINT DEFAULT 0,
    
    -- Timestamps
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    last_activity_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    closed_at TIMESTAMP
);

CREATE INDEX idx_mcp_sessions_client ON mcp_sessions(client_id);
CREATE INDEX idx_mcp_sessions_active ON mcp_sessions(is_active);
CREATE INDEX idx_mcp_sessions_last_activity ON mcp_sessions(last_activity_at DESC);

-- Insert default built-in tools
INSERT INTO mcp_tools (name, description, version, input_schema, category, provider, verified) VALUES
('search', 'Search knowledge base', '1.0.0', 
 '{"type":"object","properties":{"query":{"type":"string"},"limit":{"type":"integer"}},"required":["query"]}'::jsonb,
 'knowledge', 'builtin', true),
 
('calculator', 'Perform mathematical calculations', '1.0.0',
 '{"type":"object","properties":{"expression":{"type":"string"}},"required":["expression"]}'::jsonb,
 'utility', 'builtin', true),
 
('file_read', 'Read file content', '1.0.0',
 '{"type":"object","properties":{"path":{"type":"string"}},"required":["path"]}'::jsonb,
 'file', 'builtin', true),
 
('http_request', 'Make HTTP requests', '1.0.0',
 '{"type":"object","properties":{"url":{"type":"string"},"method":{"type":"string"},"headers":{"type":"object"},"body":{"type":"string"}},"required":["url","method"]}'::jsonb,
 'network', 'builtin', true);

-- Insert default prompt templates
INSERT INTO mcp_prompts (name, description, template, category, output_format, variables) VALUES
('question_answering', 'Answer user questions based on context', 
 'Based on the following context:\n\n{context}\n\nAnswer the question: {question}',
 'qa', 'text', '["context", "question"]'::jsonb),
 
('summarization', 'Summarize long text', 
 'Summarize the following text in {max_words} words or less:\n\n{text}',
 'summarization', 'text', '["text", "max_words"]'::jsonb),
 
('code_generation', 'Generate code from description', 
 'Generate {language} code for the following requirement:\n\n{requirement}\n\nProvide clean, well-documented code.',
 'coding', 'markdown', '["language", "requirement"]'::jsonb);
