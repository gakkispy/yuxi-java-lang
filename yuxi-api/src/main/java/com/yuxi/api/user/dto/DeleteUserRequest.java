package com.yuxi.api.user.dto;

import java.io.Serializable;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Delete user request DTO
 */
@Data
public class DeleteUserRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotNull(message = "User ID is required")
    private Integer userId;
}
