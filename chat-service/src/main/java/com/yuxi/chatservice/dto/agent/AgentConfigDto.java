package com.yuxi.chatservice.dto.agent;

import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentConfigDto {

    private Long id;

    private String name;

    private String description;

    private String icon;

    private List<String> pics;

    private List<String> examples;

    private Boolean isDefault;

    private Map<String, Object> configJson;
}
