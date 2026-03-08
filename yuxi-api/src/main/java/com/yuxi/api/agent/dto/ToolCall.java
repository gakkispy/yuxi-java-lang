package com.yuxi.api.agent.dto;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Tool Call
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ToolCall implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String id;
    private String type;
    private String name;
    private String arguments;
}
