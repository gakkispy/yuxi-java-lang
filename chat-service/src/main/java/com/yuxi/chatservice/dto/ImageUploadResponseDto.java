package com.yuxi.chatservice.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ImageUploadResponseDto {
    private boolean success;

    @JsonProperty("image_content")
    private String imageContent;

    @JsonProperty("thumbnail_content")
    private String thumbnailContent;

    private Integer width;
    private Integer height;
    private String format;

    @JsonProperty("mime_type")
    private String mimeType;

    @JsonProperty("size_bytes")
    private Long sizeBytes;

    private String error;
}
