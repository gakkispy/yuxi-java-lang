package com.yuxi.agentservice.tools;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * WebSearch Tool - Perform web searches using Tavily API
 * 
 * Phase 2 Step 10: Tool Integration
 * Integrates with Tavily Search API for real-time web information
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSearchTool {
    
    @Value("${tavily.api.key:}")
    private String tavilyApiKey;
    
    @Value("${tavily.api.url:https://api.tavily.com/search}")
    private String tavilyApiUrl;
    
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();
    
    /**
     * Search the web for current information
     * 
     * @param query Search query
     * @return Formatted search results
     */
    @Tool("Search the web for current information. Use this when you need real-time data, news, or information not in the knowledge base.")
    public String searchWeb(String query) {
        log.info("WebSearchTool.searchWeb: query={}", query);
        
        if (tavilyApiKey == null || tavilyApiKey.isBlank()) {
            log.warn("Tavily API key not configured, using placeholder response");
            return "Web search is not configured. Please set TAVILY_API_KEY environment variable.";
        }
        
        try {
            // Build Tavily API request
            Map<String, Object> requestBody = Map.of(
                "api_key", tavilyApiKey,
                "query", query,
                "max_results", 5,
                "include_answer", true
            );
            
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(tavilyApiUrl))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(requestBody)))
                .build();
            
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() != 200) {
                log.error("Tavily API error: status={}, body={}", response.statusCode(), response.body());
                return "Web search failed: " + response.body();
            }
            
            // Parse response
            @SuppressWarnings("unchecked")
            Map<String, Object> responseData = objectMapper.readValue(response.body(), Map.class);
            
            String answer = (String) responseData.get("answer");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> results = (List<Map<String, Object>>) responseData.get("results");
            
            // Format results
            StringBuilder resultBuilder = new StringBuilder();
            
            if (answer != null && !answer.isBlank()) {
                resultBuilder.append("Summary: ").append(answer).append("\n\n");
            }
            
            if (results != null && !results.isEmpty()) {
                resultBuilder.append("Search Results:\n\n");
                for (int i = 0; i < results.size(); i++) {
                    Map<String, Object> result = results.get(i);
                    resultBuilder.append(String.format("[%d] %s\n", i + 1, result.get("title")));
                    resultBuilder.append(String.format("    %s\n", result.get("content")));
                    resultBuilder.append(String.format("    URL: %s\n\n", result.get("url")));
                }
            } else {
                resultBuilder.append("No search results found for query: ").append(query);
            }
            
            return resultBuilder.toString();
            
        } catch (Exception e) {
            log.error("Error performing web search", e);
            return "Error performing web search: " + e.getMessage();
        }
    }

    public Map<String, Object> getMetadata() {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("id", "web_search");
        metadata.put("name", "web_search");
        metadata.put("description", "Search the web for current information");
        metadata.put("parameters", Map.of(
            "query", "Search query",
            "maxResults", "Maximum number of results"
        ));
        return metadata;
    }

    public Map<String, Object> search(String query, int maxResults) {
        Map<String, Object> result = new HashMap<>();
        result.put("query", query);
        result.put("maxResults", maxResults);
        result.put("output", searchWeb(query));
        return result;
    }
}
