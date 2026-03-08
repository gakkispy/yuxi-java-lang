package com.yuxi.userservice.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.userservice.dto.CreateUserRequest;
import com.yuxi.userservice.dto.UpdateProfileRequest;
import com.yuxi.userservice.dto.UpdateUserRequest;
import com.yuxi.userservice.dto.UserResponse;
import com.yuxi.userservice.entity.Department;
import com.yuxi.userservice.entity.User;
import com.yuxi.userservice.repository.DepartmentRepository;
import com.yuxi.userservice.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * User Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class UserService {
    
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    
    /**
     * Create a new user
     */
    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        // Check if username already exists
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS,
                "Username already exists: " + request.getUsername());
        }
        
        // Check if phone number already exists
        if (request.getPhoneNumber() != null && 
            userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS, 
                "Phone number already exists");
        }
        
        // Check if email already exists
        if (request.getEmail() != null && 
            userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS, 
                "Email already exists");
        }
        
        // Validate department if provided
        if (request.getDepartmentId() != null) {
            departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));
        }
        
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setEmail(request.getEmail());
        user.setPhoneNumber(request.getPhoneNumber());
        user.setRole(request.getRole());
        user.setDepartmentId(request.getDepartmentId());
        user.setIsActive(true);
        
        user = userRepository.save(user);
        log.info("User created: {}", user.getUsername());
        
        return toUserResponse(user);
    }
    
    /**
     * Get user by ID
     */
    public UserResponse getUser(Integer userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        return toUserResponse(user);
    }
    
    /**
     * Update user
     */
    @Transactional
    public UserResponse updateUser(Integer userId, UpdateUserRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        
        // Check username uniqueness
        if (request.getUsername() != null && 
            !request.getUsername().equals(user.getUsername()) &&
            userRepository.existsByUsername(request.getUsername())) {
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS, 
                "Username already exists");
        }
        
        // Check phone number uniqueness
        if (request.getPhoneNumber() != null && 
            !request.getPhoneNumber().equals(user.getPhoneNumber()) &&
            userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS, 
                "Phone number already exists");
        }
        
        // Check email uniqueness
        if (request.getEmail() != null && 
            !request.getEmail().equals(user.getEmail()) &&
            userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS, 
                "Email already exists");
        }
        
        // Validate department if provided
        if (request.getDepartmentId() != null) {
            departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DEPARTMENT_NOT_FOUND));
        }
        
        // Update fields
        if (request.getUsername() != null) user.setUsername(request.getUsername());
        if (request.getEmail() != null) user.setEmail(request.getEmail());
        if (request.getPhoneNumber() != null) user.setPhoneNumber(request.getPhoneNumber());
        if (request.getRole() != null) user.setRole(request.getRole());
        if (request.getAvatarUrl() != null) user.setAvatarUrl(request.getAvatarUrl());
        if (request.getDepartmentId() != null) user.setDepartmentId(request.getDepartmentId());
        if (request.getPassword() != null) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        if (request.getIsActive() != null) user.setIsActive(request.getIsActive());
        
        user = userRepository.save(user);
        log.info("User updated: {}", user.getUsername());
        
        return toUserResponse(user);
    }
    
    /**
     * Delete user
     */
    @Transactional
    public void deleteUser(Integer userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        
        userRepository.delete(user);
        log.info("User deleted: {}", user.getUsername());
    }
    
    /**
     * List users with pagination and filters
     */
    public PageResponse<UserResponse> listUsers(PageRequest pageRequest,
                                                String keyword,
                                                Integer departmentId,
                                                String role,
                                                Boolean isActive) {
        Pageable pageable = pageRequest.toPageable();
        Page<User> page = userRepository.searchUsers(keyword, departmentId, role, isActive, pageable);
        
        return PageResponse.<UserResponse>builder()
            .items(page.getContent().stream().map(this::toUserResponse).toList())
            .total(page.getTotalElements())
            .page(page.getNumber() + 1)
            .pageSize(page.getSize())
            .totalPages(page.getTotalPages())
            .build();
    }
    
    /**
     * Update profile (for current user)
     */
    @Transactional
    public UserResponse updateProfile(Integer userId, UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
        
        // Update password if provided
        if (request.getOldPassword() != null && request.getNewPassword() != null) {
            if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
                throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, 
                    "Old password is incorrect");
            }
            user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        }
        
        // Check email uniqueness
        if (request.getEmail() != null && 
            !request.getEmail().equals(user.getEmail()) &&
            userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS, 
                "Email already exists");
        }
        
        // Check phone number uniqueness
        if (request.getPhoneNumber() != null && 
            !request.getPhoneNumber().equals(user.getPhoneNumber()) &&
            userRepository.existsByPhoneNumber(request.getPhoneNumber())) {
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS, 
                "Phone number already exists");
        }
        
        if (request.getEmail() != null) user.setEmail(request.getEmail());
        if (request.getPhoneNumber() != null) user.setPhoneNumber(request.getPhoneNumber());
        if (request.getAvatarUrl() != null) user.setAvatarUrl(request.getAvatarUrl());
        
        user = userRepository.save(user);
        log.info("Profile updated: {}", user.getUsername());
        
        return toUserResponse(user);
    }
    
    /**
     * Convert User entity to UserResponse DTO
     */
    private UserResponse toUserResponse(User user) {
        String departmentName = null;
        if (user.getDepartmentId() != null) {
            departmentName = departmentRepository.findById(user.getDepartmentId())
                .map(Department::getName)
                .orElse(null);
        }
        
        return UserResponse.builder()
            .id(user.getId())
            .username(user.getUsername())
            .email(user.getEmail())
            .phoneNumber(user.getPhoneNumber())
            .role(user.getRole())
            .avatarUrl(user.getAvatarUrl())
            .departmentId(user.getDepartmentId())
            .departmentName(departmentName)
            .isActive(user.getIsActive())
            .createdAt(user.getCreatedAt())
            .updatedAt(user.getUpdatedAt())
            .build();
    }
}
