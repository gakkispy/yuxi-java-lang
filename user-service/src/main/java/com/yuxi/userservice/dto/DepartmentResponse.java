package com.yuxi.userservice.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Department Response DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentResponse {
    
    private Integer id;
    private String name;
    private String description;
    private Integer parentId;
    private Long userCount;
    private LocalDateTime createdAt;
}
