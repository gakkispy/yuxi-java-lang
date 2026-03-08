package com.yuxi.userservice.repository;

import java.util.List;
import java.util.Optional;

import com.yuxi.userservice.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Department Repository
 */
@Repository
public interface DepartmentRepository extends JpaRepository<Department, Integer> {
    
    Optional<Department> findByName(String name);
    
    boolean existsByName(String name);
    
    List<Department> findByParentId(Integer parentId);
    
    boolean existsByParentId(Integer parentId);
}
