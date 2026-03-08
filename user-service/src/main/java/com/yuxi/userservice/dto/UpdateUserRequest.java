package com.yuxi.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Update User Request DTO
 */
@Data
public class UpdateUserRequest {
    
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    private String username;
    
    @Email(message = "Invalid email format")
    private String email;
    
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "Invalid phone number")
    private String phoneNumber;
    
    private String role;
    
    private String avatarUrl;
    
    private Integer departmentId;
    
    @Size(min = 6, max = 100, message = "Password must be at least 6 characters")
    private String password;
    
    private Boolean isActive;
}
