package com.yuxi.api.user.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;
import lombok.Data;

/**
 * Delete response DTO
 */
@Data
public class DeleteResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
}
