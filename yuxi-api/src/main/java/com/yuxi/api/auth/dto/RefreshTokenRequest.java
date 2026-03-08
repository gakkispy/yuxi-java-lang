package com.yuxi.api.auth.dto;

import java.io.Serializable;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Refresh token request
 */
@Data
public class RefreshTokenRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotBlank(message = "Refresh token is required")
    private String refreshToken;
}
