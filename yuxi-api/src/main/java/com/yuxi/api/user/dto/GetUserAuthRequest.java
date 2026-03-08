package com.yuxi.api.user.dto;

import java.io.Serializable;

import lombok.Data;

/**
 * Get user auth request DTO
 */
@Data
public class GetUserAuthRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer userId;
    private String loginId;
}
