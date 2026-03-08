package com.yuxi.common.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
/**
 * Pagination request DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageRequest {
    @Builder.Default
    private int page = 1;
    
    @Builder.Default
    private int pageSize = 10;
    
    private String sortBy;
    
    @Builder.Default
    private String order = "asc";

    public int getOffset() {
        return (page - 1) * pageSize;
    }

    public Pageable toPageable() {
        int safePage = Math.max(page - 1, 0);
        int safePageSize = Math.max(pageSize, 1);

        if (sortBy == null || sortBy.isBlank()) {
            return org.springframework.data.domain.PageRequest.of(safePage, safePageSize);
        }

        String safeOrder = (order == null || order.isBlank()) ? "asc" : order;
        Sort sort = Sort.by(Sort.Direction.fromString(safeOrder), sortBy);
        return org.springframework.data.domain.PageRequest.of(safePage, safePageSize, sort);
    }
}
