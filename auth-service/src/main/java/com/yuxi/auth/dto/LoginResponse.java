package com.yuxi.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Login response DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {
    
    private String accessToken;
    private String tokenType;
    private Long expiresIn;
    private String refreshToken;
    
    // User info
    private Integer userId;
    private String username;
    private String role;
    private String avatarUrl;
    private String phoneNumber;
}
