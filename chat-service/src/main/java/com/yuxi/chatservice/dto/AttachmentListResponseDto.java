package com.yuxi.chatservice.dto;

import java.util.List;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AttachmentListResponseDto {
    private List<AttachmentResponseDto> attachments;
    private AttachmentLimitsDto limits;
}
