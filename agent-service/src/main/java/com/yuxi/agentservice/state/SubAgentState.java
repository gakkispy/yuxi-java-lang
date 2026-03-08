package com.yuxi.agentservice.state;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Reusable sub-agent state payload.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubAgentState implements Serializable {

    private static final long serialVersionUID = 1L;

    private String taskType;

    private String input;

    @Builder.Default
    private Map<String, Object> output = new HashMap<>();

    private String error;

    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();
}
