package com.yuxi.gatewayservice.filter;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    private static final List<String> WHITELIST = List.of(
        "/api/auth/token",
        "/api/auth/check-first-run",
        "/api/auth/initialize-admin",
        "/api/system/health",
        "/actuator/health",
        "/actuator/info",
        "/swagger-ui/**",
        "/v3/api-docs/**"
    );

    private final WebClient.Builder loadBalancedWebClientBuilder;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (HttpMethod.OPTIONS.equals(request.getMethod()) || isWhitelisted(path)) {
            return chain.filter(exchange);
        }

        String authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return writeUnauthorized(exchange.getResponse(), "Missing or invalid Authorization header");
        }

        return validateToken(authorization)
            .flatMap(result -> {
                if (!result.valid()) {
                    return writeUnauthorized(exchange.getResponse(), "Token validation failed");
                }

                ServerHttpRequest mutated = request.mutate()
                    .header("x-user-id", String.valueOf(result.userId()))
                    .header("x-user-name", result.username() == null ? "" : result.username())
                    .header("x-user-role", result.role() == null ? "" : result.role())
                    .build();

                return chain.filter(exchange.mutate().request(mutated).build());
            })
            .onErrorResume(e -> {
                log.warn("Gateway auth validation failed: {}", e.getMessage());
                return writeUnauthorized(exchange.getResponse(), "Authentication service unavailable");
            });
    }

    @Override
    public int getOrder() {
        return -100;
    }

    private Mono<AuthResult> validateToken(String authorization) {
        return loadBalancedWebClientBuilder.build()
            .get()
            .uri("lb://auth-service/api/auth/validate")
            .header(HttpHeaders.AUTHORIZATION, authorization)
            .accept(MediaType.APPLICATION_JSON)
            .retrieve()
            .bodyToMono(JsonNode.class)
            .map(this::parseAuthResult)
            .onErrorReturn(AuthResult.invalid());
    }

    private AuthResult parseAuthResult(JsonNode root) {
        if (root == null || root.path("code").asInt(500) != 200) {
            return AuthResult.invalid();
        }

        JsonNode data = root.path("data");
        if (!data.path("valid").asBoolean(false)) {
            return AuthResult.invalid();
        }

        Integer userId = data.path("userId").isInt() ? data.path("userId").asInt() : null;
        if (userId == null) {
            return AuthResult.invalid();
        }

        return new AuthResult(true, userId, data.path("username").asText(""), data.path("role").asText(""));
    }

    private boolean isWhitelisted(String path) {
        return WHITELIST.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private Mono<Void> writeUnauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = String.format("{\"code\":401,\"message\":\"%s\"}", message)
            .getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }

    private record AuthResult(boolean valid, Integer userId, String username, String role) {

        private static AuthResult invalid() {
            return new AuthResult(false, null, null, null);
        }
    }
}
