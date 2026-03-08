package com.yuxi.api.auth.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * Logout request
 */
@Data
public class LogoutRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String token;
    private Integer userId;
}
