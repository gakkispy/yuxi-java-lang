-- Create document_processing_jobs table
CREATE TABLE IF NOT EXISTS document_processing_jobs (
    job_id UUID PRIMARY KEY,
    user_id VARCHAR(100) NOT NULL,
    file_name VARCHAR(500) NOT NULL,
    file_size BIGINT NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    storage_path TEXT NOT NULL,
    status VARCHAR(50) NOT NULL, -- PENDING, PROCESSING, COMPLETED, FAILED
    error_message TEXT,
    progress INT DEFAULT 0, -- 0-100
    
    -- Processing options
    enable_ocr BOOLEAN DEFAULT false,
    extract_images BOOLEAN DEFAULT false,
    extract_metadata BOOLEAN DEFAULT true,
    
    -- Results
    extracted_text TEXT,
    page_count INT,
    word_count INT,
    language VARCHAR(10),
    
    -- Knowledge integration
    knowledge_base_id VARCHAR(100),
    indexed BOOLEAN DEFAULT false,
    
    -- Timestamps
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    
    -- Metadata
    metadata JSONB
);

-- Create indexes
CREATE INDEX idx_doc_jobs_user_id ON document_processing_jobs(user_id);
CREATE INDEX idx_doc_jobs_status ON document_processing_jobs(status);
CREATE INDEX idx_doc_jobs_created_at ON document_processing_jobs(created_at DESC);
CREATE INDEX idx_doc_jobs_kb_id ON document_processing_jobs(knowledge_base_id);

-- Create document_metadata table
CREATE TABLE IF NOT EXISTS document_metadata (
    metadata_id UUID PRIMARY KEY,
    job_id UUID NOT NULL REFERENCES document_processing_jobs(job_id) ON DELETE CASCADE,
    
    -- Document metadata
    title VARCHAR(500),
    author VARCHAR(200),
    subject VARCHAR(500),
    keywords TEXT[],
    creator VARCHAR(200),
    producer VARCHAR(200),
    creation_date TIMESTAMP,
    modification_date TIMESTAMP,
    
    -- Content metadata
    page_count INT,
    word_count INT,
    character_count INT,
    line_count INT,
    paragraph_count INT,
    
    -- Image metadata (for images)
    width INT,
    height INT,
    color_space VARCHAR(50),
    has_alpha BOOLEAN,
    
    -- OCR metadata
    ocr_confidence DOUBLE PRECISION,
    ocr_language VARCHAR(10),
    
    -- Custom metadata
    custom_fields JSONB,
    
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_doc_metadata_job_id ON document_metadata(job_id);

-- Create document_pages table (for multi-page documents)
CREATE TABLE IF NOT EXISTS document_pages (
    page_id UUID PRIMARY KEY,
    job_id UUID NOT NULL REFERENCES document_processing_jobs(job_id) ON DELETE CASCADE,
    page_number INT NOT NULL,
    
    -- Page content
    text_content TEXT,
    
    -- OCR results
    ocr_confidence DOUBLE PRECISION,
    
    -- Page metadata
    width DOUBLE PRECISION,
    height DOUBLE PRECISION,
    rotation INT DEFAULT 0,
    
    -- Images on page
    image_count INT DEFAULT 0,
    
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_doc_pages_job_id ON document_pages(job_id);
CREATE INDEX idx_doc_pages_page_number ON document_pages(job_id, page_number);

-- Create document_images table (extracted images)
CREATE TABLE IF NOT EXISTS document_images (
    image_id UUID PRIMARY KEY,
    job_id UUID NOT NULL REFERENCES document_processing_jobs(job_id) ON DELETE CASCADE,
    page_number INT,
    
    -- Image info
    file_name VARCHAR(500),
    storage_path TEXT NOT NULL,
    mime_type VARCHAR(100),
    file_size BIGINT,
    
    -- Image properties
    width INT,
    height INT,
    format VARCHAR(50),
    
    -- OCR results (if applicable)
    ocr_text TEXT,
    ocr_confidence DOUBLE PRECISION,
    
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_doc_images_job_id ON document_images(job_id);
