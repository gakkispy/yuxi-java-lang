package com.yuxi.auth.service;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.yuxi.api.user.UserService;
import com.yuxi.api.user.dto.CreateUserRequest;
import com.yuxi.api.user.dto.GetUserAuthRequest;
import com.yuxi.api.user.dto.UserAuthResponse;
import com.yuxi.auth.dto.LoginRequest;
import com.yuxi.auth.dto.LoginResponse;
import com.yuxi.auth.entity.User;
import com.yuxi.auth.repository.UserRepository;
import com.yuxi.common.constant.CommonConstants;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Authentication Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final JwtTokenService jwtTokenService;
    private final TokenBlacklistService tokenBlacklistService;
    private final PasswordEncoder passwordEncoder;

    @DubboReference(check = false, version = "1.0.0", group = "yuxi-know")
    private UserService userService;

    @Value("${jwt.access-expiration}")
    private Long accessExpiration;

    /**
     * User login
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        UserAuthResponse user = getUserAuthByLoginId(request.getUsername());
        if (user == null) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        // Check if user is active
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "User account is disabled");
        }

        // Verify password
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        // Generate tokens
        String accessToken = jwtTokenService.generateAccessToken(
                user.getUserId(), user.getUsername(), user.getRole());
        String refreshToken = jwtTokenService.generateRefreshToken(
                user.getUserId(), user.getUsername(), user.getRole());

        log.info("User logged in successfully: {}", user.getUsername());

        return LoginResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(accessExpiration / 1000) // Convert to seconds
                .refreshToken(refreshToken)
                .userId(user.getUserId())
                .username(user.getUsername())
                .role(user.getRole())
                .avatarUrl(user.getAvatarUrl())
                .phoneNumber(user.getPhoneNumber())
                .build();
    }

    /**
     * Validate token
     */
    public User validateToken(String token) {
        // Check if token is blacklisted
        if (tokenBlacklistService.isBlacklisted(token)) {
            throw new BusinessException(ErrorCode.TOKEN_INVALID, "Token has been revoked");
        }

        // Validate and extract user info from token
        Integer userId = jwtTokenService.getUserIdFromToken(token);
        
        UserAuthResponse user = getUserAuthById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "User account is disabled");
        }

        return User.builder()
                .id(user.getUserId())
                .username(user.getUsername())
                .role(user.getRole())
                .isActive(user.getIsActive())
                .avatarUrl(user.getAvatarUrl())
                .phoneNumber(user.getPhoneNumber())
                .build();
    }

    /**
     * Refresh token
     */
    public LoginResponse refreshToken(String refreshToken) {
        // Validate refresh token
        Integer userId = jwtTokenService.getUserIdFromToken(refreshToken);
        UserAuthResponse user = getUserAuthById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "User account is disabled");
        }

        // Generate new access token
        String newAccessToken = jwtTokenService.generateAccessToken(
            user.getUserId(), user.getUsername(), user.getRole());

        log.info("Token refreshed for user: {}", user.getUsername());

        return LoginResponse.builder()
                .accessToken(newAccessToken)
                .tokenType("Bearer")
                .expiresIn(accessExpiration / 1000)
                .refreshToken(refreshToken)
            .userId(user.getUserId())
                .username(user.getUsername())
                .role(user.getRole())
                .build();
    }

    /**
     * Logout - add token to blacklist
     */
    public void logout(String token) {
        // Add token to blacklist with its remaining expiration time
        long expirationSeconds = accessExpiration / 1000;
        tokenBlacklistService.addToBlacklist(token, expirationSeconds);
        
        log.info("User logged out, token blacklisted");
    }

    /**
     * Initialize super admin
     */
    @Transactional
    public User initializeSuperAdmin(String username, String password, String phoneNumber) {
        UserAuthResponse existing = getUserAuthByLoginId(username);
        if (existing != null) {
            throw new BusinessException(ErrorCode.USER_ALREADY_EXISTS);
        }

        CreateUserRequest createUserRequest = new CreateUserRequest();
        createUserRequest.setUsername(username);
        createUserRequest.setPassword(password);
        createUserRequest.setPhoneNumber(phoneNumber);
        createUserRequest.setRole(CommonConstants.ROLE_SUPER_ADMIN);

        com.yuxi.api.user.dto.UserResponse createResponse = userService.createUser(createUserRequest);
        if (createResponse == null || createResponse.getStatus() == null || createResponse.getStatus().getCode() != 200) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "Failed to initialize super admin");
        }

        log.info("Super admin initialized: {}", username);
        return User.builder()
                .id(createResponse.getId())
                .username(createResponse.getUsername())
                .role(createResponse.getRole())
                .phoneNumber(createResponse.getPhoneNumber())
                .avatarUrl(createResponse.getAvatarUrl())
                .isActive(createResponse.getIsActive())
                .build();
    }

    private UserAuthResponse getUserAuthByLoginId(String loginId) {
        if (loginId == null || loginId.isBlank()) {
            return null;
        }
        GetUserAuthRequest request = new GetUserAuthRequest();
        request.setLoginId(loginId);
        return queryUserAuth(request);
    }

    private UserAuthResponse getUserAuthById(Integer userId) {
        if (userId == null) {
            return null;
        }
        GetUserAuthRequest request = new GetUserAuthRequest();
        request.setUserId(userId);
        return queryUserAuth(request);
    }

    private UserAuthResponse queryUserAuth(GetUserAuthRequest request) {
        try {
            UserAuthResponse response = userService.getUserAuth(request);
            if (response == null || response.getStatus() == null || response.getStatus().getCode() != 200) {
                return null;
            }
            return response;
        } catch (Exception e) {
            log.error("Query user auth info failed: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE, "User service unavailable");
        }
    }
}
