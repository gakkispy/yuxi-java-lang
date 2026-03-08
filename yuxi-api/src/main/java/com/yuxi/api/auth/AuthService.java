package com.yuxi.api.auth;

import com.yuxi.api.auth.dto.*;

/**
 * Authentication Service Interface
 * Handles user authentication, token management, and validation
 */
public interface AuthService {
    
    /**
     * User authentication
     * @param request Login credentials
     * @return Login response with access token and user info
     */
    LoginResponse login(LoginRequest request);
    
    /**
     * Token validation
     * @param request Token to validate
     * @return Validation response with user info if valid
     */
    ValidationResponse validateToken(TokenRequest request);
    
    /**
     * Token refresh
     * @param request Refresh token
     * @return New access token
     */
    LoginResponse refreshToken(RefreshTokenRequest request);
    
    /**
     * Logout
     * @param request Logout request with token
     * @return Logout response
     */
    LogoutResponse logout(LogoutRequest request);
    
    /**
     * Initialize super admin (first-time setup)
     * @param request Admin initialization request
     * @return Admin user response
     */
    Boolean initializeAdmin(InitializeAdminRequest request);
}
