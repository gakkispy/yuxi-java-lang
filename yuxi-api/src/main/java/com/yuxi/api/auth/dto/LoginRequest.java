package com.yuxi.api.auth.dto;

import java.io.Serializable;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Login request DTO
 */
@Data
public class LoginRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotBlank(message = "Username is required")
    private String username;  // Can be user_id or phone_number
    
    @NotBlank(message = "Password is required")
    private String password;
    
    private String grantType = "password";
}
