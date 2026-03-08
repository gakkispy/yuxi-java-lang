package com.yuxi.knowledgeservice.dto;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class CompatBatchDocumentRequest {

    @NotEmpty(message = "file_ids is required")
    private List<String> fileIds = new ArrayList<>();

    private Map<String, Object> params = new HashMap<>();
}
