package com.yuxi.userservice.service;

import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.userservice.dto.DepartmentRequest;
import com.yuxi.userservice.dto.DepartmentResponse;
import com.yuxi.userservice.entity.Department;
import com.yuxi.userservice.repository.DepartmentRepository;
import com.yuxi.userservice.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

/**
 * Department Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DepartmentService {
    
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    
    /**
     * Create department
     */
    @Transactional
    public DepartmentResponse createDepartment(DepartmentRequest request) {
        // Check if name already exists
        if (departmentRepository.existsByName(request.getName())) {
            throw new BusinessException(ErrorCode.CONFLICT,
                "Department name already exists: " + request.getName());
        }
        
        // Validate parent department if provided
        if (request.getParentId() != null) {
            departmentRepository.findById(request.getParentId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND, 
                    "Parent department not found"));
        }
        
        Department department = new Department();
        department.setName(request.getName());
        department.setDescription(request.getDescription());
        department.setParentId(request.getParentId());
        
        department = departmentRepository.save(department);
        log.info("Department created: {}", department.getName());
        
        return toDepartmentResponse(department);
    }
    
    /**
     * Update department
     */
    @Transactional
    public DepartmentResponse updateDepartment(Integer id, DepartmentRequest request) {
        Department department = departmentRepository.findById(id)
            .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));
        
        // Check name uniqueness if changed
        if (request.getName() != null && 
            !request.getName().equals(department.getName()) &&
            departmentRepository.existsByName(request.getName())) {
            throw new BusinessException(ErrorCode.CONFLICT, 
                "Department name already exists");
        }
        
        // Validate parent department if provided
        if (request.getParentId() != null) {
            // Prevent circular reference
            if (request.getParentId().equals(id)) {
                throw new BusinessException(ErrorCode.INVALID_PARAMS, 
                    "Department cannot be its own parent");
            }
            departmentRepository.findById(request.getParentId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND, 
                    "Parent department not found"));
        }
        
        if (request.getName() != null) department.setName(request.getName());
        if (request.getDescription() != null) department.setDescription(request.getDescription());
        if (request.getParentId() != null) department.setParentId(request.getParentId());
        
        department = departmentRepository.save(department);
        log.info("Department updated: {}", department.getName());
        
        return toDepartmentResponse(department);
    }
    
    /**
     * Delete department
     */
    @Transactional
    public void deleteDepartment(Integer id) {
        Department department = departmentRepository.findById(id)
            .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));
        
        // Check if department has users
        long userCount = userRepository.countByDepartmentId(id);
        if (userCount > 0) {
            throw new BusinessException(ErrorCode.DEPARTMENT_HAS_USERS, 
                "Cannot delete department with " + userCount + " users");
        }
        
        // Check if department has child departments
        if (departmentRepository.existsByParentId(id)) {
            throw new BusinessException(ErrorCode.CONFLICT, 
                "Cannot delete department with child departments");
        }
        
        departmentRepository.delete(department);
        log.info("Department deleted: {}", department.getName());
    }
    
    /**
     * List departments with pagination
     */
    public PageResponse<DepartmentResponse> listDepartments(PageRequest pageRequest) {
        Pageable pageable = pageRequest.toPageable();
        Page<Department> page = departmentRepository.findAll(pageable);
        
        return PageResponse.<DepartmentResponse>builder()
            .items(page.getContent().stream().map(this::toDepartmentResponse).toList())
            .total(page.getTotalElements())
            .page(page.getNumber() + 1)
            .pageSize(page.getSize())
            .totalPages(page.getTotalPages())
            .build();
    }
    
    /**
     * Get department by ID
     */
    public DepartmentResponse getDepartment(Integer id) {
        Department department = departmentRepository.findById(id)
            .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));
        return toDepartmentResponse(department);
    }
    
    /**
     * Convert Department entity to DepartmentResponse DTO
     */
    private DepartmentResponse toDepartmentResponse(Department department) {
        long userCount = userRepository.countByDepartmentId(department.getId());
        
        return DepartmentResponse.builder()
            .id(department.getId())
            .name(department.getName())
            .description(department.getDescription())
            .parentId(department.getParentId())
            .userCount(userCount)
            .createdAt(department.getCreatedAt())
            .build();
    }
}
