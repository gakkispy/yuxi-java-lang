package com.yuxi.api.user.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.Data;

/**
 * Avatar response DTO
 */
@Data
public class AvatarResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String avatarUrl;
    private Status status;
}
