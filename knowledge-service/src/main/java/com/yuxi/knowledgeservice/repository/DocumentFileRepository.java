package com.yuxi.knowledgeservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.yuxi.knowledgeservice.entity.DocumentFile;

/**
 * Document File Repository
 */
@Repository
public interface DocumentFileRepository extends JpaRepository<DocumentFile, String> {
    
    List<DocumentFile> findByDbId(String dbId);
    
    Page<DocumentFile> findByDbId(String dbId, Pageable pageable);
    
    Page<DocumentFile> findByDbIdAndStatus(String dbId, String status, Pageable pageable);
    
    Optional<DocumentFile> findByContentHash(String contentHash);
    
    Optional<DocumentFile> findByDbIdAndFileId(String dbId, String fileId);

    List<DocumentFile> findByDbIdAndParentId(String dbId, String parentId);

    List<DocumentFile> findByDbIdAndIsFolder(String dbId, Boolean isFolder);
    
    long countByDbId(String dbId);
    
    long countByDbIdAndStatus(String dbId, String status);
    
    @Modifying
    @Query("UPDATE DocumentFile f SET f.status = :status, f.errorMessage = :error WHERE f.fileId = :fileId")
    void updateFileStatus(@Param("fileId") String fileId, 
                         @Param("status") String status, 
                         @Param("error") String error);

    @Modifying
    @Query("UPDATE DocumentFile f SET f.parentId = :parentId WHERE f.dbId = :dbId AND f.fileId = :fileId")
    void updateParent(@Param("dbId") String dbId,
                      @Param("fileId") String fileId,
                      @Param("parentId") String parentId);
}
