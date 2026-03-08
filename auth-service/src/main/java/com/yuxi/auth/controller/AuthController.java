package com.yuxi.auth.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.yuxi.auth.dto.InitAdminRequest;
import com.yuxi.auth.dto.LoginRequest;
import com.yuxi.auth.dto.LoginResponse;
import com.yuxi.auth.dto.TokenValidationResponse;
import com.yuxi.auth.entity.User;
import com.yuxi.auth.service.AuthService;
import com.yuxi.common.dto.Result;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Authentication REST controller
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthService authService;

    @PostMapping("/token")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        log.info("Login attempt for user: {}", request.getUsername());
        LoginResponse response = authService.login(request);
        return Result.success(response);
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestHeader("Authorization") String authorization) {
        log.info("Logout request");
        String token = extractToken(authorization);
        authService.logout(token);
        return Result.success();
    }

    @GetMapping("/validate")
    public Result<TokenValidationResponse> validateToken(@RequestHeader("Authorization") String authorization) {
        log.info("Token validation request");
        String token = extractToken(authorization);
        User user = authService.validateToken(token);
        
        TokenValidationResponse response = TokenValidationResponse.builder()
                .valid(true)
                .userId(user.getId())
                .username(user.getUsername())
                .role(user.getRole())
                .build();
        
        return Result.success(response);
    }

    @PostMapping("/refresh")
    public Result<LoginResponse> refreshToken(@RequestBody String refreshToken) {
        log.info("Token refresh request");
        LoginResponse response = authService.refreshToken(refreshToken);
        return Result.success(response);
    }

    @PostMapping("/initialize-admin")
    public Result<Void> initializeAdmin(@Valid @RequestBody InitAdminRequest request) {
        log.info("Initialize super admin request: {}", request.getUsername());
        authService.initializeSuperAdmin(
                request.getUsername(),
                request.getPassword(),
                request.getPhoneNumber()
        );
        return Result.success();
    }

    /**
     * Extract token from Authorization header
     */
    private String extractToken(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring(7);
        }
        throw new IllegalArgumentException("Invalid authorization header");
    }
}
