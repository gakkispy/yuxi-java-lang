/*
 * @Date: 2026-02-03 10:42:57
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-05 12:54:33
 * @FilePath: /java/yuxi-api/src/main/java/com/yuxi/api/user/dto/UpdateProfileRequest.java
 */
package com.yuxi.api.user.dto;

import java.io.Serializable;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Update profile request DTO
 */
@Data
public class UpdateProfileRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotNull(message = "User ID is required")
    private Integer userId;
    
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
