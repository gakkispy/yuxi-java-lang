package com.yuxi.agentservice.tools;

import java.util.Map;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DynamicToolDefinition {

    private String name;
    private String description;
    private Map<String, Object> parameters;
    private ToolExecutor executor;

    @FunctionalInterface
    public interface ToolExecutor {
        Map<String, Object> execute(Map<String, Object> args);
    }
}
