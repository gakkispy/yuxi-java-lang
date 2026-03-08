package com.yuxi.chatservice.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AttachmentResponseDto {

    @JsonProperty("file_id")
    private String fileId;

    @JsonProperty("file_name")
    private String fileName;

    @JsonProperty("file_type")
    private String fileType;

    @JsonProperty("file_size")
    private Long fileSize;

    private String status;

    @JsonProperty("uploaded_at")
    private String uploadedAt;

    private Boolean truncated;
}
