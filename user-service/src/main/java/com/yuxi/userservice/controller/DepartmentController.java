package com.yuxi.userservice.controller;

import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.dto.Result;
import com.yuxi.userservice.dto.DepartmentRequest;
import com.yuxi.userservice.dto.DepartmentResponse;
import com.yuxi.userservice.service.DepartmentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

/**
 * Department REST Controller
 */
@RestController
@RequestMapping("/api/departments")
@RequiredArgsConstructor
public class DepartmentController {
    
    private final DepartmentService departmentService;
    
    /**
     * Create department
     */
    @PostMapping
    public Result<DepartmentResponse> createDepartment(@Valid @RequestBody DepartmentRequest request) {
        DepartmentResponse response = departmentService.createDepartment(request);
        return Result.success(response);
    }
    
    /**
     * Get department by ID
     */
    @GetMapping("/{id}")
    public Result<DepartmentResponse> getDepartment(@PathVariable Integer id) {
        DepartmentResponse response = departmentService.getDepartment(id);
        return Result.success(response);
    }
    
    /**
     * Update department
     */
    @PutMapping("/{id}")
    public Result<DepartmentResponse> updateDepartment(@PathVariable Integer id,
                                                       @Valid @RequestBody DepartmentRequest request) {
        DepartmentResponse response = departmentService.updateDepartment(id, request);
        return Result.success(response);
    }
    
    /**
     * Delete department
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteDepartment(@PathVariable Integer id) {
        departmentService.deleteDepartment(id);
        return Result.success();
    }
    
    /**
     * List departments with pagination
     */
    @GetMapping
    public Result<PageResponse<DepartmentResponse>> listDepartments(PageRequest pageRequest) {
        PageResponse<DepartmentResponse> response = departmentService.listDepartments(pageRequest);
        return Result.success(response);
    }
}
