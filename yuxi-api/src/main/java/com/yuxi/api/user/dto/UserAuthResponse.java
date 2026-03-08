package com.yuxi.api.user.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.Data;

/**
 * User auth response DTO
 */
@Data
public class UserAuthResponse implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer userId;
    private String username;
    private String role;
    private Boolean isActive;
    private String passwordHash;
    private String phoneNumber;
    private String avatarUrl;
    private Status status;
}
