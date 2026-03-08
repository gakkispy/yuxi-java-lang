package com.yuxi.api.agent.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Agent Information
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentInfo implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String id;
    private String name;
    private String description;
    private List<String> examples;
    private List<Map<String, Object>> configurableItems;
    private Boolean hasCheckpointer;
    private List<String> capabilities;
    private String implementationLanguage;
    private Boolean available;
}
