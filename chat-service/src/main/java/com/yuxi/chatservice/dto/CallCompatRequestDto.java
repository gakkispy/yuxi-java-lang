package com.yuxi.chatservice.dto;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CallCompatRequestDto {

    @NotBlank(message = "query is required")
    private String query;

    private Map<String, Object> meta;
}
