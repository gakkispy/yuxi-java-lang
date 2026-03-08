package com.yuxi.api.auth.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;
import lombok.Data;

/**
 * Login response DTO
 */
@Data
public class LoginResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String accessToken;
    private String tokenType;
    private Integer userId;
    private String username;
    private String userIdLogin;
    private String phoneNumber;
    private String avatar;
    private String role;
    private Integer departmentId;
    private String departmentName;
    private Status status;
}
