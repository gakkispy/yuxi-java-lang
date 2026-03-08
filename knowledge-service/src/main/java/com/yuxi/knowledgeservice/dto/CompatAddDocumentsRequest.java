package com.yuxi.knowledgeservice.dto;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
public class CompatAddDocumentsRequest {

    @NotEmpty(message = "items is required")
    private List<String> items = new ArrayList<>();

    private Map<String, Object> params = new HashMap<>();
}
