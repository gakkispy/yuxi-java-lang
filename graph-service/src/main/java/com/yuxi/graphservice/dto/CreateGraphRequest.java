package com.yuxi.graphservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Create Graph Request
 */
@Data
public class CreateGraphRequest {
    
    @NotBlank(message = "Name is required")
    private String name;
    
    private String description;
    
    @NotBlank(message = "Knowledge base ID is required")
    private String kbId;
    
    @NotNull(message = "User ID is required")
    private Integer userId;
}
