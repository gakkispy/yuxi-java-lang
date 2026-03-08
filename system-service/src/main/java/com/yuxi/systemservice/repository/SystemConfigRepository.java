package com.yuxi.systemservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.systemservice.entity.SystemConfig;

/**
 * System Config Repository
 */
@Repository
public interface SystemConfigRepository extends JpaRepository<SystemConfig, Integer> {
    
    List<SystemConfig> findByCategory(String category);
    
    Optional<SystemConfig> findByCategoryAndConfigKey(String category, String configKey);
    
    void deleteByCategoryAndConfigKey(String category, String configKey);
}
