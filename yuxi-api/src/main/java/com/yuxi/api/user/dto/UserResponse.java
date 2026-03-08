package com.yuxi.api.user.dto;

import com.yuxi.api.common.Status;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * User response DTO
 */
@Data
public class UserResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Integer id;
    private String username;
    private String email;
    private String phoneNumber;
    private String role;
    private String avatarUrl;
    private Integer departmentId;
    private String departmentName;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Status status;
}
