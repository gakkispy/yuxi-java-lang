package com.yuxi.api.knowledge;

import com.yuxi.api.knowledge.dto.*;

/**
 * Knowledge Service Interface
 */
public interface KnowledgeService {
    
    /**
     * Create a knowledge base
     */
    CreateKBResponse createKnowledgeBase(CreateKBRequest request);
    
    /**
     * List knowledge bases with pagination and filtering
     */
    ListKBResponse listKnowledgeBases(ListKBRequest request);
    
    /**
     * Get knowledge base details
     */
    GetKBResponse getKnowledgeBase(GetKBRequest request);
    
    /**
     * Update knowledge base
     */
    UpdateKBResponse updateKnowledgeBase(UpdateKBRequest request);
    
    /**
     * Delete knowledge base
     */
    DeleteKBResponse deleteKnowledgeBase(DeleteKBRequest request);
    
    /**
     * List files in a knowledge base
     */
    ListFilesResponse listFiles(ListFilesRequest request);
    
    /**
     * Delete a file from knowledge base
     */
    DeleteFileResponse deleteFile(DeleteFileRequest request);
    
    /**
     * Process document (trigger parsing and indexing)
     */
    ProcessDocumentResponse processDocument(ProcessDocumentRequest request);
}
