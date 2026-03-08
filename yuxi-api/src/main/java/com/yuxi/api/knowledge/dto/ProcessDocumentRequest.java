package com.yuxi.api.knowledge.dto;

import java.io.Serializable;
import java.util.Map;

import lombok.Data;

@Data
public class ProcessDocumentRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String dbId;
    private String filePath;
    private String parserType;
    private Map<String, String> options;
}
