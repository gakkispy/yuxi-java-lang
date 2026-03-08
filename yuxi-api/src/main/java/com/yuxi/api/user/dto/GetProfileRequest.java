package com.yuxi.api.user.dto;

import java.io.Serializable;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Get profile request DTO
 */
@Data
public class GetProfileRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotNull(message = "User ID is required")
    private Integer userId;
}
