package com.yuxi.chatservice.dto.agent;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentConfigCreateRequestDto {

    @NotBlank(message = "name cannot be blank")
    private String name;

    private String description;

    private String icon;

    private List<String> pics;

    private List<String> examples;

    private Map<String, Object> configJson;

    @Builder.Default
    private Boolean setDefault = false;
}
