package com.yuxi.userservice.repository;

import java.util.Optional;

import com.yuxi.userservice.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * User Repository
 */
@Repository
public interface UserRepository extends JpaRepository<User, Integer> {
    
    Optional<User> findByUsername(String username);
    
    Optional<User> findByPhoneNumber(String phoneNumber);
    
    Optional<User> findByEmail(String email);
    
    boolean existsByUsername(String username);
    
    boolean existsByPhoneNumber(String phoneNumber);
    
    boolean existsByEmail(String email);
    
    @Query("SELECT u FROM User u WHERE " +
           "(:keyword IS NULL OR u.username LIKE %:keyword% OR u.email LIKE %:keyword% OR u.phoneNumber LIKE %:keyword%) " +
           "AND (:departmentId IS NULL OR u.departmentId = :departmentId) " +
           "AND (:role IS NULL OR u.role = :role)" +
           "AND (:isActive IS NULL OR u.isActive = :isActive)")
    Page<User> searchUsers(@Param("keyword") String keyword,
                           @Param("departmentId") Integer departmentId,
                           @Param("role") String role,
                           @Param("isActive") Boolean isActive,
                           Pageable pageable);
    
    long countByDepartmentId(Integer departmentId);
}
