package com.yuxi.auth.dubbo;

import com.yuxi.api.auth.AuthService;
import com.yuxi.api.auth.dto.*;
import com.yuxi.api.common.Status;
import com.yuxi.auth.entity.User;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Dubbo Authentication Service Implementation
 * Exposes auth operations via Apache Dubbo RPC
 */
@DubboService(version = "1.0.0", group = "yuxi-know", timeout = 5000)
@Component
@Slf4j
@RequiredArgsConstructor
public class AuthDubboServiceImpl implements AuthService {

    private final com.yuxi.auth.service.AuthService authService;

    @Override
    public LoginResponse login(LoginRequest request) {
        try {
            log.info("Dubbo login request for user: {}", request.getUsername());

            // Convert API DTO to internal DTO
            com.yuxi.auth.dto.LoginRequest internalRequest = new com.yuxi.auth.dto.LoginRequest();
            internalRequest.setUsername(request.getUsername());
            internalRequest.setPassword(request.getPassword());
            internalRequest.setGrantType(request.getGrantType());
            
            // Call internal service
            com.yuxi.auth.dto.LoginResponse internalResponse = authService.login(internalRequest);
            
            // Convert internal response to API response
            LoginResponse response = new LoginResponse();
            response.setAccessToken(internalResponse.getAccessToken());
            response.setTokenType(internalResponse.getTokenType());
            response.setUserId(internalResponse.getUserId());
            response.setUsername(internalResponse.getUsername());
            response.setUserIdLogin(internalResponse.getUsername());  // Same as username
            response.setPhoneNumber(internalResponse.getPhoneNumber());
            response.setAvatar(internalResponse.getAvatarUrl());
            response.setRole(internalResponse.getRole());
            response.setStatus(Status.success("Login successful"));
            
            log.info("Dubbo login successful for user: {}", request.getUsername());
            return response;
            
        } catch (Exception e) {
            log.error("Dubbo login error: {}", e.getMessage(), e);
            LoginResponse response = new LoginResponse();
            response.setStatus(Status.error(401, e.getMessage()));
            return response;
        }
    }

    @Override
    public ValidationResponse validateToken(TokenRequest request) {
        try {
            log.info("Dubbo token validation request");
            
            // Call internal service
            com.yuxi.auth.entity.User user = authService.validateToken(request.getToken());
            
            // Build response
            ValidationResponse response = new ValidationResponse();
            response.setValid(true);
            response.setUserId(user.getId());
            response.setUsername(user.getUsername());
            response.setRole(user.getRole());
            response.setStatus(Status.success("Token is valid"));
            
            return response;
            
        } catch (Exception e) {
            log.error("Dubbo token validation error: {}", e.getMessage(), e);
            ValidationResponse response = new ValidationResponse();
            response.setValid(false);
            response.setStatus(Status.error(401, e.getMessage()));
            return response;
        }
    }

    @Override
    public LoginResponse refreshToken(RefreshTokenRequest request) {
        try {
            log.info("Dubbo token refresh request");
            
            // Call internal service
            com.yuxi.auth.dto.LoginResponse internalResponse = 
                authService.refreshToken(request.getRefreshToken());
            
            // Convert to API response
            LoginResponse response = new LoginResponse();
            response.setAccessToken(internalResponse.getAccessToken());
            response.setTokenType(internalResponse.getTokenType());
            response.setUserId(internalResponse.getUserId());
            response.setUsername(internalResponse.getUsername());
            response.setStatus(Status.success("Token refreshed successfully"));
            
            return response;
            
        } catch (Exception e) {
            log.error("Dubbo token refresh error: {}", e.getMessage(), e);
            LoginResponse response = new LoginResponse();
            response.setStatus(Status.error(401, e.getMessage()));
            return response;
        }
    }

    @Override
    public LogoutResponse logout(LogoutRequest request) {
        try {
            log.info("Dubbo logout request for user: {}", request.getUserId());
            
            // Call internal service
            authService.logout(request.getToken());
            
            // Build response
            LogoutResponse response = new LogoutResponse();
            response.setStatus(Status.success("Logout successful"));
            
            return response;
            
        } catch (Exception e) {
            log.error("Dubbo logout error: {}", e.getMessage(), e);
            LogoutResponse response = new LogoutResponse();
            response.setStatus(Status.error(500, e.getMessage()));
            return response;
        }
    }

    @Override
    public Boolean initializeAdmin(InitializeAdminRequest request) {
        try {
            log.info("Dubbo initialize admin request for username: {}", request.getUsername());
            
            // Convert to internal DTO
            com.yuxi.auth.dto.InitAdminRequest internalRequest = new com.yuxi.auth.dto.InitAdminRequest();
            internalRequest.setUsername(request.getUsername());
            internalRequest.setPassword(request.getPassword());
            internalRequest.setPhoneNumber(request.getPhoneNumber());
            
            // Call internal service
            User user = authService.initializeSuperAdmin(
                    request.getUsername(),
                    request.getPassword(),
                    request.getPhoneNumber()
            );
            
            return true;
            
        } catch (Exception e) {
            log.error("Dubbo initialize admin error: {}", e.getMessage(), e);
            return false;
        }
    }
}
