package com.yuxi.api.auth.dto;

import java.io.Serializable;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Token validation request
 */
@Data
public class TokenRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotBlank(message = "Token is required")
    private String token;
}
