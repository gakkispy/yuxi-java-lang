package com.yuxi.agentservice.agent.base;

import java.util.List;

import com.yuxi.api.agent.dto.AgentInfo;

/**
 * Shared base abstraction for graph-based agents.
 */
public abstract class BaseGraphAgent {

    protected AgentInfo buildAgentInfo(
            String id,
            String name,
            String description,
            List<String> capabilities) {
        return AgentInfo.builder()
            .id(id)
            .name(name)
            .description(description)
            .examples(List.of())
            .hasCheckpointer(true)
            .configurableItems(List.of())
            .capabilities(capabilities == null ? List.of() : capabilities)
            .implementationLanguage("java")
            .available(true)
            .build();
    }
}
