package com.yuxi.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Update Profile Request DTO
 */
@Data
public class UpdateProfileRequest {
    
    @Email(message = "Invalid email format")
    private String email;
    
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "Invalid phone number")
    private String phoneNumber;
    
    private String avatarUrl;
    
    @Size(min = 6, max = 100, message = "Old password must be at least 6 characters")
    private String oldPassword;
    
    @Size(min = 6, max = 100, message = "New password must be at least 6 characters")
    private String newPassword;
}
