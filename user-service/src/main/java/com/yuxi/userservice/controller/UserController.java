package com.yuxi.userservice.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.dto.Result;
import com.yuxi.userservice.dto.CreateUserRequest;
import com.yuxi.userservice.dto.UpdateProfileRequest;
import com.yuxi.userservice.dto.UpdateUserRequest;
import com.yuxi.userservice.dto.UserResponse;
import com.yuxi.userservice.service.MinioService;
import com.yuxi.userservice.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * User REST Controller
 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    
    private final UserService userService;
    private final MinioService minioService;
    
    /**
     * Create user
     */
    @PostMapping
    public Result<UserResponse> createUser(@Valid @RequestBody CreateUserRequest request) {
        UserResponse response = userService.createUser(request);
        return Result.success(response);
    }
    
    /**
     * Get user by ID
     */
    @GetMapping("/{userId}")
    public Result<UserResponse> getUser(@PathVariable Integer userId) {
        UserResponse response = userService.getUser(userId);
        return Result.success(response);
    }
    
    /**
     * Update user
     */
    @PutMapping("/{userId}")
    public Result<UserResponse> updateUser(@PathVariable Integer userId,
                                           @Valid @RequestBody UpdateUserRequest request) {
        UserResponse response = userService.updateUser(userId, request);
        return Result.success(response);
    }
    
    /**
     * Delete user
     */
    @DeleteMapping("/{userId}")
    public Result<Void> deleteUser(@PathVariable Integer userId) {
        userService.deleteUser(userId);
        return Result.success();
    }
    
    /**
     * List users with pagination and filters
     */
    @GetMapping
    public Result<PageResponse<UserResponse>> listUsers(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer departmentId,
            @RequestParam(required = false) String role) {
        
        PageRequest pageRequest = PageRequest.builder().page(page)
            .pageSize(pageSize)
            .sortBy("id")
            .order("asc")
            .build();
        PageResponse<UserResponse> response = userService.listUsers(
            pageRequest, keyword, departmentId, role, true);
        return Result.success(response);
    }
    
    /**
     * Get current user profile
     */
    @GetMapping("/profile")
    public Result<UserResponse> getProfile(@RequestHeader("x-user-id") Integer userId) {
        UserResponse response = userService.getUser(userId);
        return Result.success(response);
    }
    
    /**
     * Update current user profile
     */
    @PutMapping("/profile")
    public Result<UserResponse> updateProfile(@RequestHeader("x-user-id") Integer userId,
                                              @Valid @RequestBody UpdateProfileRequest request) {
        UserResponse response = userService.updateProfile(userId, request);
        return Result.success(response);
    }
    
    /**
     * Upload avatar
     */
    @PostMapping("/avatar")
    public Result<String> uploadAvatar(@RequestHeader("x-user-id") Integer userId,
                                       @RequestParam("file") MultipartFile file) {
        String avatarUrl = minioService.uploadAvatar(file);
        
        // Update user avatar URL
        UpdateUserRequest updateRequest = new UpdateUserRequest();
        updateRequest.setAvatarUrl(avatarUrl);
        userService.updateUser(userId, updateRequest);
        
        return Result.success(avatarUrl);
    }
}
