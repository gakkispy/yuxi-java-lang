package com.yuxi.knowledgeservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.knowledgeservice.entity.KnowledgeBase;

/**
 * Knowledge Base Repository
 */
@Repository
public interface KnowledgeBaseRepository extends JpaRepository<KnowledgeBase, String> {
    
    List<KnowledgeBase> findByUserId(Integer userId);
    
    Page<KnowledgeBase> findByUserId(Integer userId, Pageable pageable);
    
    Page<KnowledgeBase> findByUserIdAndKbType(Integer userId, String kbType, Pageable pageable);
    
    Optional<KnowledgeBase> findByDbIdAndUserId(String dbId, Integer userId);
    
    boolean existsByNameAndUserId(String name, Integer userId);
    
    long countByUserId(Integer userId);
}
