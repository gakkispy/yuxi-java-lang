package com.yuxi.api.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * Initialize admin request
 */
@Data
public class InitializeAdminRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotBlank(message = "Username is required")
    private String username;
    
    @NotBlank(message = "Password is required")
    private String password;
    
    private String phoneNumber;
}
