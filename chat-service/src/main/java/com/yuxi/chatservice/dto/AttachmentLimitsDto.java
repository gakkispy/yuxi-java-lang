package com.yuxi.chatservice.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AttachmentLimitsDto {

    @JsonProperty("allowed_extensions")
    private List<String> allowedExtensions;

    @JsonProperty("max_size_bytes")
    private Long maxSizeBytes;
}
