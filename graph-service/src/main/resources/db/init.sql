-- Create graph database
CREATE DATABASE IF NOT EXISTS yuxi_graph;

-- Use graph database
\c yuxi_graph;

-- Create graph_metadata table
CREATE TABLE IF NOT EXISTS graph_metadata (
    graph_id VARCHAR(36) PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    kb_id VARCHAR(36) NOT NULL,
    user_id INTEGER NOT NULL,
    node_count INTEGER DEFAULT 0,
    edge_count INTEGER DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    INDEX idx_user_id (user_id),
    INDEX idx_kb_id (kb_id),
    INDEX idx_updated_at (updated_at DESC)
);

-- Create trigger to update updated_at automatically
CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ language 'plpgsql';

CREATE TRIGGER update_graph_metadata_updated_at 
    BEFORE UPDATE ON graph_metadata
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();
