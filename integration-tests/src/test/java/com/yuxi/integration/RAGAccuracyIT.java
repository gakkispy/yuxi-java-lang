package com.yuxi.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.yuxi.integration.base.BaseIntegrationTest;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import reactor.test.StepVerifier;

@DisplayName("RAG Accuracy Integration Tests")
@EnabledIfEnvironmentVariable(named = "RUN_RAG_ACCURACY", matches = "true")
class RAGAccuracyIT extends BaseIntegrationTest {

    @Test
    @DisplayName("Should keep average semantic similarity above threshold")
    void testSemanticSimilarityThreshold() throws IOException {
        RagCase[] cases = objectMapper.readValue(
                new File("src/test/resources/rag-regression-cases.json"),
                RagCase[].class);

        double averageSimilarity = Arrays.stream(cases)
                .mapToDouble(this::executeAndScore)
                .average()
                .orElse(0.0);

        assertThat(averageSimilarity).isGreaterThanOrEqualTo(0.85);
    }

    @Test
    @DisplayName("Should keep regression script available")
    void testRegressionScriptAvailable() {
        Path scriptPath = Path.of("scripts", "run-knowledge-semantic-regression.ps1");
        assertThat(scriptPath.toFile()).exists();
    }

    @Test
    @DisplayName("Should expose response latency in acceptable range")
    void testLatencyBudget() {
        Map<String, Object> request = new HashMap<>();
        request.put("message", "请解释向量检索与关键词检索的差异");
        request.put("agentId", "chatbot");

        long start = System.currentTimeMillis();

        StepVerifier.create(
                        agentClient.post()
                                .uri("/api/v1/agent/execute")
                                .bodyValue(request)
                                .retrieve()
                                .bodyToMono(Map.class)
                                .timeout(getTimeout()))
                .assertNext(response -> assertThat(response.get("output")).isNotNull())
                .verifyComplete();

        long elapsed = System.currentTimeMillis() - start;
        assertThat(elapsed).isLessThan(2000L);
    }

    private double executeAndScore(RagCase ragCase) {
        Map<String, Object> request = new HashMap<>();
        request.put("message", ragCase.query);
        request.put("agentId", "chatbot");
        request.put("knowledgeBaseIds", ragCase.knowledgeBaseIds);

        Map<String, Object> response = agentClient.post()
                .uri("/api/v1/agent/execute")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(Map.class)
                .block(getTimeout());

        assertThat(response).isNotNull();
        String actual = String.valueOf(response.get("output"));
        return cosineSimilarity(tokenize(ragCase.expectedAnswer), tokenize(actual));
    }

    private Set<String> tokenize(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^\\p{IsAlphabetic}\\p{IsDigit}]+"))
                .filter(token -> !token.isBlank())
                .collect(Collectors.toSet());
    }

    private double cosineSimilarity(Set<String> expectedTokens, Set<String> actualTokens) {
        if (expectedTokens.isEmpty() || actualTokens.isEmpty()) {
            return 0.0;
        }

        long overlap = expectedTokens.stream().filter(actualTokens::contains).count();
        return overlap / Math.sqrt((double) expectedTokens.size() * actualTokens.size());
    }

    private static class RagCase {
        public String query;
        public String expectedAnswer;
        public List<Long> knowledgeBaseIds;
    }
}
