package com.yuxi.api.user.dto;

import java.io.Serializable;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Avatar upload request DTO
 */
@Data
public class AvatarUploadRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    @NotNull(message = "User ID is required")
    private Integer userId;
    
    @NotNull(message = "File data is required")
    private byte[] fileData;
    
    @NotNull(message = "File name is required")
    private String fileName;
    
    private String contentType;
}
