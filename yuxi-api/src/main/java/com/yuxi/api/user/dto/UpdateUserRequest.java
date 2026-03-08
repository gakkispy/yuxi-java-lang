/*
 * @Date: 2026-02-03 10:42:53
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-05 13:55:35
 * @FilePath: /java/yuxi-api/src/main/java/com/yuxi/api/user/dto/UpdateUserRequest.java
 */
package com.yuxi.api.user.dto;

import java.io.Serializable;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Update user request DTO
 */
@Data
public class UpdateUserRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotNull(message = "User ID is required")
    private Integer userId;
    
    private String username;
    
    private String password;
    
    @Email(message = "Invalid email format")
    private String email;
    
    private String phoneNumber;
    
    private String role;
    
    private String avatarUrl;
    
    private Integer departmentId;

    private Boolean isActive;
}
