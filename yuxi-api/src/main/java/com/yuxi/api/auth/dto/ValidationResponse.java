package com.yuxi.api.auth.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;
import lombok.Data;

/**
 * Token validation response
 */
@Data
public class ValidationResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Boolean valid;
    private Integer userId;
    private String username;
    private String role;
    private Status status;
}
