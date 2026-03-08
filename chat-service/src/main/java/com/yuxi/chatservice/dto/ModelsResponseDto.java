package com.yuxi.chatservice.dto;

import java.util.List;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ModelsResponseDto {
    private List<String> models;
}
