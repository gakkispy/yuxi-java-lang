package com.yuxi.api.user.dto;

import com.yuxi.api.common.PaginationRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * List users request DTO
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ListUsersRequest extends PaginationRequest {
    private static final long serialVersionUID = 1L;
    
    private String role;
    private Integer departmentId;
    private Boolean isActive;
}
