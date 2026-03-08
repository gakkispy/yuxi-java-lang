package com.yuxi.api.agent.dto;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Tool Information
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToolInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String id;
    private String name;
    private String description;
    private String parametersSchema;
    private Boolean available;
}
