package com.yuxi.api.task.dto;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Get User Active Task Count Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetUserActiveTaskCountRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Integer userId;
}
