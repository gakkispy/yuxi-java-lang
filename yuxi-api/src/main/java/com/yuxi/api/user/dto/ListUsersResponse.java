package com.yuxi.api.user.dto;

import java.io.Serializable;
import java.util.List;

import com.yuxi.api.common.PaginationMeta;
import com.yuxi.api.common.Status;
import lombok.Data;

/**
 * List users response DTO
 */
@Data
public class ListUsersResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private List<UserResponse> users;
    private PaginationMeta pagination;
    private Status status;
}
