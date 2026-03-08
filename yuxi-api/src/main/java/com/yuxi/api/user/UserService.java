package com.yuxi.api.user;

import com.yuxi.api.user.dto.AvatarResponse;
import com.yuxi.api.user.dto.AvatarUploadRequest;
import com.yuxi.api.user.dto.CreateUserRequest;
import com.yuxi.api.user.dto.DeleteResponse;
import com.yuxi.api.user.dto.DeleteUserRequest;
import com.yuxi.api.user.dto.GetProfileRequest;
import com.yuxi.api.user.dto.GetUserAuthRequest;
import com.yuxi.api.user.dto.GetUserRequest;
import com.yuxi.api.user.dto.ListUsersRequest;
import com.yuxi.api.user.dto.ListUsersResponse;
import com.yuxi.api.user.dto.UpdateProfileRequest;
import com.yuxi.api.user.dto.UpdateUserRequest;
import com.yuxi.api.user.dto.UserAuthResponse;
import com.yuxi.api.user.dto.UserResponse;

/**
 * User Service Interface
 * Handles user management and profile operations
 */
public interface UserService {
    
    /**
     * Create a new user
     * @param request User creation request
     * @return User response with created user info
     */
    UserResponse createUser(CreateUserRequest request);
    
    /**
     * Get user by ID
     * @param request Get user request with user ID
     * @return User response with user info
     */
    UserResponse getUser(GetUserRequest request);
    
    /**
     * Update user
     * @param request User update request
     * @return User response with updated user info
     */
    UserResponse updateUser(UpdateUserRequest request);
    
    /**
     * Delete user
     * @param request Delete user request with user ID
     * @return Delete response
     */
    DeleteResponse deleteUser(DeleteUserRequest request);
    
    /**
     * List users with pagination
     * @param request List users request with pagination
     * @return List of users with pagination metadata
     */
    ListUsersResponse listUsers(ListUsersRequest request);
    
    /**
     * Get current user profile
     * @param request Get profile request with user ID
     * @return User response with profile info
     */
    UserResponse getProfile(GetProfileRequest request);
    
    /**
     * Update current user profile
     * @param request Update profile request
     * @return User response with updated profile
     */
    UserResponse updateProfile(UpdateProfileRequest request);
    
    /**
     * Upload avatar
     * @param request Avatar upload request with file data
     * @return Avatar response with URL
     */
    AvatarResponse uploadAvatar(AvatarUploadRequest request);

    /**
     * Get user auth info by login identifier or user id.
     *
     * @param request auth query request
     * @return auth view of user
     */
    UserAuthResponse getUserAuth(GetUserAuthRequest request);
}
