package com.yuxi.api.user.dto;

import java.io.Serializable;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * Create user request DTO
 */
@Data
public class CreateUserRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotBlank(message = "Username is required")
    private String username;
    
    @NotBlank(message = "Password is required")
    private String password;
    
    @Email(message = "Invalid email format")
    private String email;
    
    private String phoneNumber;
    
    @NotBlank(message = "Role is required")
    private String role;  // "user", "admin", "superadmin"
    
    private Integer departmentId;
}
