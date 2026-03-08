package com.yuxi.agentservice.service;

import static org.assertj.core.api.Assertions.*;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.mcp.client.common.autoconfigure.McpClientAutoConfiguration;
import org.springframework.ai.mcp.client.common.autoconfigure.McpToolCallbackAutoConfiguration;
import org.springframework.ai.mcp.client.webflux.autoconfigure.StreamableHttpWebFluxTransportAutoConfiguration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuxi.agentservice.config.AgentConfigProperties;

class McpGatewayClientRuntimeIT {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(
            JacksonAutoConfiguration.class,
            McpClientAutoConfiguration.class,
            McpToolCallbackAutoConfiguration.class,
            StreamableHttpWebFluxTransportAutoConfiguration.class
        ))
        .withUserConfiguration(TestConfig.class)
        .withPropertyValues(
            "agent.mcp.enabled=true",
            "spring.ai.mcp.client.enabled=true",
            "spring.ai.mcp.client.type=SYNC",
            "spring.ai.mcp.client.toolcallback.enabled=true",
            "spring.ai.mcp.client.annotation-scanner.enabled=false",
            "spring.ai.mcp.client.streamable-http.connections.gateway.url=http://localhost:8091",
            "spring.ai.mcp.client.streamable-http.connections.gateway.endpoint=/mcp"
        );

    @Test
    void runtimeSmoke_discoverAndInvoke_viaSpringAiStarterClient() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(SyncMcpToolCallbackProvider.class);

            McpGatewayClient gatewayClient = context.getBean(McpGatewayClient.class);
            var tools = gatewayClient.discoverTools(Set.of("gateway"));

            assertThat(tools).isNotEmpty();

            String calculatorToolName = tools.stream()
                .map(McpGatewayClient.McpToolDescriptor::getName)
                .filter(name -> name != null && name.contains("calculator"))
                .findFirst()
                .orElse(tools.getFirst().getName());

            String response = gatewayClient.invokeTool(
                calculatorToolName,
                Map.of("expression", "1+2"),
                "runtime-smoke"
            );

            assertThat(response).isNotBlank();
            assertThat(response).doesNotContain("MCP tool execution failed");
        });
    }

    @Configuration
    static class TestConfig {

        @Bean
        AgentConfigProperties agentConfigProperties() {
            AgentConfigProperties properties = new AgentConfigProperties();
            properties.getMcp().setEnabled(true);
            return properties;
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        McpGatewayClient mcpGatewayClient(
            ObjectProvider<SyncMcpToolCallbackProvider> provider,
            AgentConfigProperties agentConfigProperties,
            ObjectMapper objectMapper
        ) {
            return new McpGatewayClient(provider, agentConfigProperties, objectMapper);
        }
    }
}
