package com.yuxi.api.auth.dto;

import com.yuxi.api.common.Status;
import lombok.Data;

import java.io.Serializable;

/**
 * Logout response
 */
@Data
public class LogoutResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
}
