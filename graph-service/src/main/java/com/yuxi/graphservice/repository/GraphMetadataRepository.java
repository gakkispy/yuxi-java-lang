package com.yuxi.graphservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.yuxi.graphservice.entity.GraphMetadata;

/**
 * Graph Metadata Repository
 */
@Repository
public interface GraphMetadataRepository extends JpaRepository<GraphMetadata, String> {
    
    /**
     * Find by user ID
     */
    Page<GraphMetadata> findByUserIdOrderByUpdatedAtDesc(Integer userId, Pageable pageable);
    
    /**
     * Find by user ID and KB ID
     */
    Page<GraphMetadata> findByUserIdAndKbIdOrderByUpdatedAtDesc(
        Integer userId, 
        String kbId, 
        Pageable pageable
    );
    
    /**
     * Find by graph ID and user ID (ownership check)
     */
    Optional<GraphMetadata> findByGraphIdAndUserId(String graphId, Integer userId);
    
    /**
     * Find by KB ID
     */
    List<GraphMetadata> findByKbId(String kbId);
    
    /**
     * Update node count
     */
    @Modifying
    @Query("UPDATE GraphMetadata g SET g.nodeCount = g.nodeCount + :delta WHERE g.graphId = :graphId")
    void updateNodeCount(@Param("graphId") String graphId, @Param("delta") int delta);
    
    /**
     * Update edge count
     */
    @Modifying
    @Query("UPDATE GraphMetadata g SET g.edgeCount = g.edgeCount + :delta WHERE g.graphId = :graphId")
    void updateEdgeCount(@Param("graphId") String graphId, @Param("delta") int delta);
}
