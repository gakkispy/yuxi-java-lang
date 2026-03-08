package com.yuxi.api.common;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Pagination request DTO for list operations
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaginationRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Integer page = 1;
    private Integer pageSize = 10;
    
    /**
     * Get the offset for database queries
     */
    public int getOffset() {
        return (page - 1) * pageSize;
    }
}
