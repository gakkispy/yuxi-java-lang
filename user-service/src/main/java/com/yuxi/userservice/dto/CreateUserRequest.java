package com.yuxi.userservice.dto;

import javax.validation.constraints.Email;
import javax.validation.constraints.Pattern;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Create User Request DTO
 */
@Data
public class CreateUserRequest {
    
    @NotBlank(message = "Username is required")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    private String username;
    
    @NotBlank(message = "Password is required")
    @Size(min = 6, max = 100, message = "Password must be at least 6 characters")
    private String password;
    
    @Email(message = "Invalid email format")
    private String email;
    
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "Invalid phone number")
    private String phoneNumber;
    
    @NotBlank(message = "Role is required")
    private String role;
    
    private Integer departmentId;
}
