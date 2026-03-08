package com.yuxi.systemservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.systemservice.entity.ModelProvider;

/**
 * Model Provider Repository
 */
@Repository
public interface ModelProviderRepository extends JpaRepository<ModelProvider, String> {
    
    List<ModelProvider> findByProviderType(String providerType);
    
    Optional<ModelProvider> findByName(String name);
    
    List<ModelProvider> findByIsActiveTrue();
    
    List<ModelProvider> findByProviderTypeAndIsActiveTrue(String providerType);
}
