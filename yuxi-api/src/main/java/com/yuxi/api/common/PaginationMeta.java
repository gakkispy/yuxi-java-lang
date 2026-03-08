package com.yuxi.api.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Pagination metadata for list responses
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaginationMeta implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Long total;
    private Integer page;
    private Integer pageSize;
    private Integer totalPages;
    
    public static PaginationMeta of(Long total, Integer page, Integer pageSize) {
        int totalPages = (int) Math.ceil((double) total / pageSize);
        return new PaginationMeta(total, page, pageSize, totalPages);
    }
}
