package com.yuxi.api.agent.dto;

import java.io.Serializable;

import com.yuxi.api.common.Status;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Complete Response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String content;
    private String model;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer totalTokens;
}
