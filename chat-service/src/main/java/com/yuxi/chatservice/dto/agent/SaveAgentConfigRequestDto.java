package com.yuxi.chatservice.dto.agent;

import java.util.Map;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveAgentConfigRequestDto {

    @NotNull(message = "config cannot be null")
    private Map<String, Object> config;
}
