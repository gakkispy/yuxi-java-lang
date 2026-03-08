package com.yuxi.agentservice.registry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.annotation.PostConstruct;

import org.springframework.stereotype.Component;

import com.yuxi.agentservice.agent.IAgent;
import com.yuxi.api.agent.dto.AgentInfo;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class AgentRegistry {

    private static final String DEFAULT_AGENT_ID = "chatbot";

    private final List<IAgent> discoveredAgents;
    private final Map<String, IAgent> agentsById = new LinkedHashMap<>();

    public AgentRegistry(List<IAgent> discoveredAgents) {
        this.discoveredAgents = discoveredAgents == null ? List.of() : discoveredAgents;
    }

    @PostConstruct
    public void init() {
        for (IAgent agent : discoveredAgents) {
            AgentInfo info = agent.getInfo();
            if (info == null || info.getId() == null || info.getId().isBlank()) {
                log.warn("Skip registering agent with invalid metadata: {}", agent.getClass().getName());
                continue;
            }
            agentsById.put(info.getId(), agent);
        }
        log.info("AgentRegistry initialized with {} agent(s): {}", agentsById.size(), agentsById.keySet());
    }

    public Optional<IAgent> getAgent(String agentId) {
        if (agentId == null || agentId.isBlank()) {
            return Optional.ofNullable(agentsById.get(DEFAULT_AGENT_ID));
        }
        return Optional.ofNullable(agentsById.get(agentId));
    }

    public IAgent getRequiredOrDefault(String agentId) {
        return getAgent(agentId)
            .orElseGet(() -> agentsById.get(DEFAULT_AGENT_ID));
    }

    public List<AgentInfo> listAgentInfos() {
        List<AgentInfo> infos = new ArrayList<>();
        for (IAgent agent : agentsById.values()) {
            infos.add(agent.getInfo());
        }
        return infos;
    }

    public Optional<AgentInfo> getAgentInfo(String agentId) {
        return getAgent(agentId).map(IAgent::getInfo);
    }
}
