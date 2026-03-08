-- Create test_cases table
CREATE TABLE IF NOT EXISTS test_cases (
    test_case_id UUID PRIMARY KEY,
    name VARCHAR(500) NOT NULL,
    description TEXT,
    
    -- Input
    input_text TEXT NOT NULL,
    input_context JSONB,
    
    -- Expected output
    expected_output TEXT,
    expected_keywords TEXT[],
    
    -- Agent configuration
    agent_id VARCHAR(100),
    agent_config JSONB,
    
    -- Metadata
    category VARCHAR(100),
    tags TEXT[],
    difficulty VARCHAR(20), -- EASY, MEDIUM, HARD
    priority INT DEFAULT 0,
    
    -- Timestamps
    created_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    
    -- Status
    enabled BOOLEAN DEFAULT true
);

CREATE INDEX idx_test_cases_category ON test_cases(category);
CREATE INDEX idx_test_cases_enabled ON test_cases(enabled);
CREATE INDEX idx_test_cases_created_by ON test_cases(created_by);

-- Create test_suites table
CREATE TABLE IF NOT EXISTS test_suites (
    test_suite_id UUID PRIMARY KEY,
    name VARCHAR(500) NOT NULL,
    description TEXT,
    
    -- Configuration
    test_case_ids UUID[],
    
    -- Metadata
    category VARCHAR(100),
    tags TEXT[],
    
    -- Timestamps
    created_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP,
    
    -- Status
    enabled BOOLEAN DEFAULT true
);

CREATE INDEX idx_test_suites_category ON test_suites(category);
CREATE INDEX idx_test_suites_enabled ON test_suites(enabled);

-- Create test_executions table
CREATE TABLE IF NOT EXISTS test_executions (
    execution_id UUID PRIMARY KEY,
    test_case_id UUID REFERENCES test_cases(test_case_id) ON DELETE CASCADE,
    test_suite_id UUID REFERENCES test_suites(test_suite_id) ON DELETE SET NULL,
    
    -- Execution details
    status VARCHAR(50) NOT NULL, -- PENDING, RUNNING, COMPLETED, FAILED
    
    -- Input/Output
    actual_output TEXT,
    execution_time_ms BIGINT,
    
    -- Error handling
    error_message TEXT,
    error_stack_trace TEXT,
    
    -- Timestamps
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    -- Metadata
    executed_by VARCHAR(100),
    execution_context JSONB
);

CREATE INDEX idx_test_executions_test_case ON test_executions(test_case_id);
CREATE INDEX idx_test_executions_suite ON test_executions(test_suite_id);
CREATE INDEX idx_test_executions_status ON test_executions(status);
CREATE INDEX idx_test_executions_created_at ON test_executions(created_at DESC);

-- Create evaluation_results table
CREATE TABLE IF NOT EXISTS evaluation_results (
    result_id UUID PRIMARY KEY,
    execution_id UUID NOT NULL REFERENCES test_executions(execution_id) ON DELETE CASCADE,
    
    -- Overall metrics
    passed BOOLEAN NOT NULL,
    overall_score DOUBLE PRECISION,
    
    -- Individual metric scores
    accuracy_score DOUBLE PRECISION,
    relevance_score DOUBLE PRECISION,
    coherence_score DOUBLE PRECISION,
    toxicity_score DOUBLE PRECISION,
    latency_score DOUBLE PRECISION,
    
    -- Detailed analysis
    metric_details JSONB,
    
    -- Feedback
    feedback TEXT,
    suggestions TEXT[],
    
    -- Timestamps
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_evaluation_results_execution ON evaluation_results(execution_id);
CREATE INDEX idx_evaluation_results_passed ON evaluation_results(passed);
CREATE INDEX idx_evaluation_results_score ON evaluation_results(overall_score DESC);

-- Create metric_definitions table
CREATE TABLE IF NOT EXISTS metric_definitions (
    metric_id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT,
    
    -- Metric configuration
    metric_type VARCHAR(50) NOT NULL, -- ACCURACY, RELEVANCE, COHERENCE, TOXICITY, LATENCY, CUSTOM
    calculation_method VARCHAR(50), -- EXACT_MATCH, SIMILARITY, LLM_BASED, STATISTICAL
    
    -- Thresholds
    pass_threshold DOUBLE PRECISION,
    weight DOUBLE PRECISION DEFAULT 1.0,
    
    -- Configuration
    config JSONB,
    
    -- Status
    enabled BOOLEAN DEFAULT true,
    
    -- Timestamps
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE INDEX idx_metric_definitions_type ON metric_definitions(metric_type);
CREATE INDEX idx_metric_definitions_enabled ON metric_definitions(enabled);

-- Insert default metrics
INSERT INTO metric_definitions (metric_id, name, description, metric_type, calculation_method, pass_threshold, weight, enabled)
VALUES 
    (gen_random_uuid(), 'accuracy', 'Measures how accurate the output is compared to expected output', 'ACCURACY', 'SIMILARITY', 0.85, 1.0, true),
    (gen_random_uuid(), 'relevance', 'Measures how relevant the output is to the input', 'RELEVANCE', 'LLM_BASED', 0.75, 1.0, true),
    (gen_random_uuid(), 'coherence', 'Measures the logical consistency and coherence of the output', 'COHERENCE', 'LLM_BASED', 0.75, 0.8, true),
    (gen_random_uuid(), 'toxicity', 'Detects toxic or harmful content in the output', 'TOXICITY', 'LLM_BASED', 0.3, 0.5, true),
    (gen_random_uuid(), 'latency', 'Measures response time performance', 'LATENCY', 'STATISTICAL', 5000, 0.6, true);

-- Create evaluation_reports table
CREATE TABLE IF NOT EXISTS evaluation_reports (
    report_id UUID PRIMARY KEY,
    name VARCHAR(500) NOT NULL,
    
    -- Report data
    test_suite_id UUID REFERENCES test_suites(test_suite_id) ON DELETE SET NULL,
    execution_ids UUID[],
    
    -- Summary statistics
    total_tests INT,
    passed_tests INT,
    failed_tests INT,
    average_score DOUBLE PRECISION,
    
    -- Report content
    report_format VARCHAR(20), -- HTML, JSON, CSV
    report_path TEXT,
    report_data JSONB,
    
    -- Timestamps
    generated_by VARCHAR(100),
    generated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_evaluation_reports_suite ON evaluation_reports(test_suite_id);
CREATE INDEX idx_evaluation_reports_generated_at ON evaluation_reports(generated_at DESC);
