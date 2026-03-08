package com.yuxi.api.user.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * Get user request DTO
 */
@Data
public class GetUserRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotNull(message = "User ID is required")
    private Integer userId;
}
