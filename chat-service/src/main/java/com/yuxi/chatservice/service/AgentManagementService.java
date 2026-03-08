package com.yuxi.chatservice.service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.api.agent.AgentService;
import com.yuxi.api.agent.dto.AgentInfo;
import com.yuxi.api.agent.dto.GetAgentInfoRequest;
import com.yuxi.api.agent.dto.GetAgentInfoResponse;
import com.yuxi.api.agent.dto.ListAgentsRequest;
import com.yuxi.api.agent.dto.ListAgentsResponse;
import com.yuxi.chatservice.dto.agent.AgentConfigCreateRequestDto;
import com.yuxi.chatservice.dto.agent.AgentConfigDto;
import com.yuxi.chatservice.dto.agent.AgentConfigUpdateRequestDto;
import com.yuxi.chatservice.dto.agent.AgentStateDataDto;
import com.yuxi.chatservice.entity.AgentConfigProfile;
import com.yuxi.chatservice.entity.DefaultAgentSetting;
import com.yuxi.chatservice.repository.AgentConfigProfileRepository;
import com.yuxi.chatservice.repository.ChatMessageRepository;
import com.yuxi.chatservice.repository.ChatSessionRepository;
import com.yuxi.chatservice.repository.DefaultAgentSettingRepository;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AgentManagementService {

    private static final String GLOBAL_DEFAULT_AGENT_KEY = "GLOBAL_DEFAULT_AGENT";

    private final AgentConfigProfileRepository agentConfigProfileRepository;
    private final DefaultAgentSettingRepository defaultAgentSettingRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ObjectMapper objectMapper;

    @DubboReference(check = false)
    private AgentService agentService;

    public String getDefaultAgentId() {
        Optional<DefaultAgentSetting> setting = defaultAgentSettingRepository.findById(GLOBAL_DEFAULT_AGENT_KEY);
        if (setting.isPresent() && setting.get().getDefaultAgentId() != null && !setting.get().getDefaultAgentId().isBlank()) {
            return setting.get().getDefaultAgentId();
        }

        return listAvailableAgents().stream()
            .map(AgentInfo::getId)
            .filter(Objects::nonNull)
            .findFirst()
            .orElse("");
    }

    @Transactional
    public String setDefaultAgentId(String agentId) {
        ensureAgentExists(agentId);

        DefaultAgentSetting setting = defaultAgentSettingRepository.findById(GLOBAL_DEFAULT_AGENT_KEY)
            .orElseGet(() -> {
                DefaultAgentSetting data = new DefaultAgentSetting();
                data.setSettingKey(GLOBAL_DEFAULT_AGENT_KEY);
                return data;
            });
        setting.setDefaultAgentId(agentId);
        defaultAgentSettingRepository.save(setting);

        return agentId;
    }

    public List<AgentInfo> listAvailableAgents() {
        ListAgentsResponse response = agentService.listAgents(ListAgentsRequest.builder().build());
        if (response == null || response.getStatus() == null || response.getStatus().getCode() == null || response.getStatus().getCode() != 200) {
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
        return response.getAgents() != null ? response.getAgents() : List.of();
    }

    public AgentInfo getAgentInfo(String agentId) {
        GetAgentInfoResponse response = agentService.getAgentInfo(GetAgentInfoRequest.builder().agentId(agentId).build());
        if (response == null || response.getStatus() == null || response.getStatus().getCode() == null || response.getStatus().getCode() != 200 || response.getAgent() == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
        return response.getAgent();
    }

    public List<AgentConfigDto> listConfigs(Integer userId, String agentId) {
        ensureAgentExists(agentId);
        return agentConfigProfileRepository.findByUserIdAndAgentIdOrderByCreatedAtDesc(userId, agentId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    public AgentConfigDto getConfig(Integer userId, String agentId, Long configId) {
        ensureAgentExists(agentId);
        AgentConfigProfile profile = agentConfigProfileRepository.findByIdAndUserIdAndAgentId(configId, userId, agentId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        return toDto(profile);
    }

    @Transactional
    public AgentConfigDto createConfig(Integer userId, String agentId, AgentConfigCreateRequestDto request) {
        ensureAgentExists(agentId);

        AgentConfigProfile profile = new AgentConfigProfile();
        profile.setUserId(userId);
        profile.setAgentId(agentId);
        profile.setName(request.getName());
        profile.setDescription(request.getDescription());
        profile.setIcon(request.getIcon());
        profile.setPics(writeJson(request.getPics()));
        profile.setExamples(writeJson(request.getExamples()));
        profile.setConfigJson(writeJson(request.getConfigJson()));
        profile.setIsDefault(Boolean.TRUE.equals(request.getSetDefault()));

        if (Boolean.TRUE.equals(request.getSetDefault())) {
            clearDefault(userId, agentId);
        }

        AgentConfigProfile saved = agentConfigProfileRepository.save(profile);
        return toDto(saved);
    }

    @Transactional
    public AgentConfigDto updateConfig(Integer userId, String agentId, Long configId, AgentConfigUpdateRequestDto request) {
        ensureAgentExists(agentId);
        AgentConfigProfile profile = agentConfigProfileRepository.findByIdAndUserIdAndAgentId(configId, userId, agentId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        if (request.getName() != null) {
            profile.setName(request.getName());
        }
        if (request.getDescription() != null) {
            profile.setDescription(request.getDescription());
        }
        if (request.getIcon() != null) {
            profile.setIcon(request.getIcon());
        }
        if (request.getPics() != null) {
            profile.setPics(writeJson(request.getPics()));
        }
        if (request.getExamples() != null) {
            profile.setExamples(writeJson(request.getExamples()));
        }
        if (request.getConfigJson() != null) {
            profile.setConfigJson(writeJson(request.getConfigJson()));
        }

        AgentConfigProfile saved = agentConfigProfileRepository.save(profile);
        return toDto(saved);
    }

    @Transactional
    public AgentConfigDto setDefaultConfig(Integer userId, String agentId, Long configId) {
        ensureAgentExists(agentId);
        AgentConfigProfile profile = agentConfigProfileRepository.findByIdAndUserIdAndAgentId(configId, userId, agentId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));

        clearDefault(userId, agentId);
        profile.setIsDefault(true);
        AgentConfigProfile saved = agentConfigProfileRepository.save(profile);
        return toDto(saved);
    }

    @Transactional
    public void deleteConfig(Integer userId, String agentId, Long configId) {
        ensureAgentExists(agentId);
        AgentConfigProfile profile = agentConfigProfileRepository.findByIdAndUserIdAndAgentId(configId, userId, agentId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        agentConfigProfileRepository.delete(profile);
    }

    public AgentStateDataDto getAgentState(Integer userId, String agentId, String threadId) {
        ensureAgentExists(agentId);
        var session = chatSessionRepository.findBySessionIdAndUserId(threadId, userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));

        if (!agentId.equals(session.getAgentId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }

        long messageCount = chatMessageRepository.countBySessionId(threadId);
        boolean completed = chatMessageRepository.findTopBySessionIdOrderByCreatedAtDesc(threadId)
            .map(m -> "assistant".equalsIgnoreCase(m.getRole()))
            .orElse(false);

        return AgentStateDataDto.builder()
            .agentId(agentId)
            .threadId(threadId)
            .messageCount((int) messageCount)
            .completed(completed)
            .build();
    }

    public Map<String, Object> getRuntimeConfig(Integer userId, String agentId) {
        ensureAgentExists(agentId);
        return agentConfigProfileRepository.findByUserIdAndAgentIdAndIsDefaultTrue(userId, agentId)
            .map(profile -> readJsonMap(profile.getConfigJson()))
            .orElse(Map.of());
    }

    @Transactional
    public void saveRuntimeConfig(Integer userId, String agentId, Map<String, Object> config) {
        ensureAgentExists(agentId);

        AgentConfigProfile profile = agentConfigProfileRepository.findByUserIdAndAgentIdAndIsDefaultTrue(userId, agentId)
            .orElseGet(() -> {
                AgentConfigProfile created = new AgentConfigProfile();
                created.setUserId(userId);
                created.setAgentId(agentId);
                created.setName("default");
                created.setDescription("Default runtime config");
                created.setIsDefault(true);
                return created;
            });

        profile.setConfigJson(writeJson(config));
        agentConfigProfileRepository.save(profile);
    }

    private void clearDefault(Integer userId, String agentId) {
        agentConfigProfileRepository.findByUserIdAndAgentIdAndIsDefaultTrue(userId, agentId)
            .ifPresent(existing -> {
                existing.setIsDefault(false);
                agentConfigProfileRepository.save(existing);
            });
    }

    private void ensureAgentExists(String agentId) {
        boolean exists = listAvailableAgents().stream()
            .map(AgentInfo::getId)
            .anyMatch(id -> id != null && id.equals(agentId));
        if (!exists) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
    }

    private AgentConfigDto toDto(AgentConfigProfile profile) {
        return AgentConfigDto.builder()
            .id(profile.getId())
            .name(profile.getName())
            .description(profile.getDescription())
            .icon(profile.getIcon())
            .pics(readJsonList(profile.getPics()))
            .examples(readJsonList(profile.getExamples()))
            .isDefault(Boolean.TRUE.equals(profile.getIsDefault()))
            .configJson(readJsonMap(profile.getConfigJson()))
            .build();
    }

    private String writeJson(Object value) {
        try {
            return value == null ? null : objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    private List<String> readJsonList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private Map<String, Object> readJsonMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }
}
