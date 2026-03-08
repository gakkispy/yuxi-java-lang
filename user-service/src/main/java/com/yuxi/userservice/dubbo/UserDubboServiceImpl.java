package com.yuxi.userservice.dubbo;

import java.util.stream.Collectors;

import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.yuxi.api.common.PaginationMeta;
import com.yuxi.api.common.Status;
import com.yuxi.api.user.UserService;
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
import com.yuxi.common.dto.PageRequest;
import com.yuxi.common.dto.PageResponse;
import com.yuxi.common.util.CustomMultipartFile;
import com.yuxi.userservice.mapper.CreateUserRequestMapper;
import com.yuxi.userservice.mapper.UpdateProfileRequestMapper;
import com.yuxi.userservice.mapper.UpdateUserRequestMapper;
import com.yuxi.userservice.mapper.UserResponseMapper;
import com.yuxi.userservice.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Dubbo User Service Implementation
 * Exposes user management operations via Apache Dubbo RPC
 */
@DubboService(version = "1.0.0", group = "yuxi-know", timeout = 5000)
@Component
@Slf4j
@RequiredArgsConstructor
public class UserDubboServiceImpl implements UserService {

    private final com.yuxi.userservice.service.UserService userService;
    private final com.yuxi.userservice.service.MinioService minioService;
    private final UserRepository userRepository;

    @Override
    public UserResponse createUser(CreateUserRequest request) {
        try {
            log.info("Dubbo createUser: {}", request.getUsername());
            
            // Convert API DTO to internal DTO
            com.yuxi.userservice.dto.CreateUserRequest internalRequest = 
                CreateUserRequestMapper.INSTANCE.toInternalCreateUserRequest(request);
            
            // Call internal service
            com.yuxi.userservice.dto.UserResponse internalResponse = 
                userService.createUser(internalRequest);
            
            // Convert to API response
            return UserResponseMapper.INSTANCE.toApiUserResponse(internalResponse, Status.success("User created successfully"));
            
        } catch (Exception e) {
            log.error("Dubbo createUser error: {}", e.getMessage(), e);
            UserResponse response = new UserResponse();
            response.setStatus(Status.error(400, e.getMessage()));
            return response;
        }
    }

    @Override
    public UserResponse getUser(GetUserRequest request) {
        try {
            log.info("Dubbo getUser: {}", request.getUserId());
            
            // Call internal service
            com.yuxi.userservice.dto.UserResponse internalResponse = 
                userService.getUser(request.getUserId());
            
            // Convert to API response
            return UserResponseMapper.INSTANCE.toApiUserResponse(internalResponse, Status.success());
            
        } catch (Exception e) {
            log.error("Dubbo getUser error: {}", e.getMessage(), e);
            UserResponse response = new UserResponse();
            response.setStatus(Status.error(404, e.getMessage()));
            return response;
        }
    }

    @Override
    public UserResponse updateUser(UpdateUserRequest request) {
        try {
            log.info("Dubbo updateUser: {}", request.getUserId());
            
            // Convert API DTO to internal DTO
            com.yuxi.userservice.dto.UpdateUserRequest internalRequest = 
                UpdateUserRequestMapper.INSTANCE.toInternalUpdateUserRequest(request);
            
            // Call internal service
            com.yuxi.userservice.dto.UserResponse internalResponse = 
                userService.updateUser(request.getUserId(), internalRequest);
            
            // Convert to API response
            return UserResponseMapper.INSTANCE.toApiUserResponse(internalResponse, Status.success("User updated successfully"));
            
        } catch (Exception e) {
            log.error("Dubbo updateUser error: {}", e.getMessage(), e);
            UserResponse response = new UserResponse();
            response.setStatus(Status.error(400, e.getMessage()));
            return response;
        }
    }

    @Override
    public DeleteResponse deleteUser(DeleteUserRequest request) {
        try {
            log.info("Dubbo deleteUser: {}", request.getUserId());
            
            // Call internal service
            userService.deleteUser(request.getUserId());
            
            // Build response
            DeleteResponse response = new DeleteResponse();
            response.setStatus(Status.success("User deleted successfully"));
            
            return response;
            
        } catch (Exception e) {
            log.error("Dubbo deleteUser error: {}", e.getMessage(), e);
            DeleteResponse response = new DeleteResponse();
            response.setStatus(Status.error(400, e.getMessage()));
            return response;
        }
    }

    @Override
    public ListUsersResponse listUsers(ListUsersRequest request) {
        try {
            log.info("Dubbo listUsers: page={}, pageSize={}", request.getPage(), request.getPageSize());
            
            // Create page request
            PageRequest pageRequest = PageRequest.builder().
                page(request.getPage()).
                pageSize(request.getPageSize()).
                build();
            
            // Call internal service with filters
            PageResponse<com.yuxi.userservice.dto.UserResponse> pageResponse =
                userService.listUsers(pageRequest,
                    null,
                    request.getDepartmentId(),
                    request.getRole(),
                    request.getIsActive());
            
            // Convert to API response
            ListUsersResponse response = new ListUsersResponse();
            response.setUsers(pageResponse.getItems().stream()
                .map(u -> UserResponseMapper.INSTANCE.toApiUserResponse(u, null))
                .collect(Collectors.toList()));
            response.setPagination(PaginationMeta.of(
                pageResponse.getTotal(),
                request.getPage(),
                request.getPageSize()
            ));
            response.setStatus(Status.success());
            
            return response;
            
        } catch (Exception e) {
            log.error("Dubbo listUsers error: {}", e.getMessage(), e);
            ListUsersResponse response = new ListUsersResponse();
            response.setStatus(Status.error(500, e.getMessage()));
            return response;
        }
    }

    @Override
    public UserResponse getProfile(GetProfileRequest request) {
        try {
            log.info("Dubbo getProfile: {}", request.getUserId());
            
            // Call internal service (same as getUser)
            com.yuxi.userservice.dto.UserResponse internalResponse = 
                userService.getUser(request.getUserId());
            
            // Convert to API response
            return UserResponseMapper.INSTANCE.toApiUserResponse(internalResponse, Status.success());
            
        } catch (Exception e) {
            log.error("Dubbo getProfile error: {}", e.getMessage(), e);
            UserResponse response = new UserResponse();
            response.setStatus(Status.error(404, e.getMessage()));
            return response;
        }
    }

    @Override
    public UserResponse updateProfile(UpdateProfileRequest request) {
        try {
            log.info("Dubbo updateProfile: {}", request.getUserId());
            
            // Convert API DTO to internal DTO (profile update has limited fields)
            com.yuxi.userservice.dto.UpdateProfileRequest internalRequest = 
                UpdateProfileRequestMapper.INSTANCE.toInternalUpdateProfileRequest(request);
            
            // Call internal service
            com.yuxi.userservice.dto.UserResponse internalResponse = 
                userService.updateProfile(request.getUserId(), internalRequest);
            
            // Convert to API response
            return UserResponseMapper.INSTANCE.toApiUserResponse(internalResponse, Status.success("Profile updated successfully"));
            
        } catch (Exception e) {
            log.error("Dubbo updateProfile error: {}", e.getMessage(), e);
            UserResponse response = new UserResponse();
            response.setStatus(Status.error(400, e.getMessage()));
            return response;
        }
    }

    @Override
    public AvatarResponse uploadAvatar(AvatarUploadRequest request) {
        try {
            log.info("Dubbo uploadAvatar: userId={}, fileName={}", 
                     request.getUserId(), request.getFileName());
            

            // Prepare MultipartFile from byte array
            MultipartFile avatarFile = new CustomMultipartFile(
                request.getFileData(),
                request.getFileName()
            );
            // Upload to MinIO
            String avatarUrl = minioService.uploadAvatar(avatarFile);
            
            // Update user's avatar URL
            com.yuxi.userservice.dto.UpdateUserRequest updateRequest = 
                new com.yuxi.userservice.dto.UpdateUserRequest();
            updateRequest.setAvatarUrl(avatarUrl);
            userService.updateUser(request.getUserId(), updateRequest);
            
            // Build response
            AvatarResponse response = new AvatarResponse();
            response.setAvatarUrl(avatarUrl);
            response.setStatus(Status.success("Avatar uploaded successfully"));
            
            return response;
            
        } catch (Exception e) {
            log.error("Dubbo uploadAvatar error: {}", e.getMessage(), e);
            AvatarResponse response = new AvatarResponse();
            response.setStatus(Status.error(400, e.getMessage()));
            return response;
        }
    }

    @Override
    public UserAuthResponse getUserAuth(GetUserAuthRequest request) {
        try {
            com.yuxi.userservice.entity.User user = null;
            if (request.getUserId() != null) {
                user = userRepository.findById(request.getUserId()).orElse(null);
            } else if (request.getLoginId() != null && !request.getLoginId().isBlank()) {
                user = userRepository.findByUsername(request.getLoginId())
                        .or(() -> userRepository.findByPhoneNumber(request.getLoginId()))
                        .orElse(null);
            }

            if (user == null) {
                UserAuthResponse response = new UserAuthResponse();
                response.setStatus(Status.notFound("User not found"));
                return response;
            }

            UserAuthResponse response = new UserAuthResponse();
            response.setUserId(user.getId());
            response.setUsername(user.getUsername());
            response.setRole(user.getRole());
            response.setIsActive(user.getIsActive());
            response.setPasswordHash(user.getPassword());
            response.setPhoneNumber(user.getPhoneNumber());
            response.setAvatarUrl(user.getAvatarUrl());
            response.setStatus(Status.success());
            return response;
        } catch (Exception e) {
            log.error("Dubbo getUserAuth error: {}", e.getMessage(), e);
            UserAuthResponse response = new UserAuthResponse();
            response.setStatus(Status.internalError(e.getMessage()));
            return response;
        }
    }
}
