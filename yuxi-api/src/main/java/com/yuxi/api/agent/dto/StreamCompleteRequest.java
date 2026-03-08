package com.yuxi.api.agent.dto;

import java.io.Serializable;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Stream Complete Request
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StreamCompleteRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String provider;
    private List<LLMMessage> messages;
    private Double temperature;
    private Integer maxTokens;
    private String sessionId;
}
