package com.yuxi.api.agent.dto;

import java.io.Serializable;
import java.util.List;

import com.yuxi.api.common.Status;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Stream Complete Response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StreamCompleteResponse implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private Status status;
    private String sessionId;
    private List<String> chunks;
    private Boolean done;
}
