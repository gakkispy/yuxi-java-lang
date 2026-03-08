# Gateway User Context Contract

## Purpose

This document defines the **single source of truth** for user context keys propagated from API Gateway to all Java microservices.

## Canonical Keys (Required)

- HTTP headers:
  - `x-user-id`
  - `x-user-role`
  - `x-user-name`
- Dubbo attachment:
  - `x-user-id`
- Servlet request attributes (inside services):
  - `userId`
  - `userRole`
  - `username`

## Hard Rules

1. Only the canonical keys above are allowed in production code.
2. Do **not** introduce or read legacy keys such as:
   - `X-User-Id`, `X-User-Role`, `X-User-Name`
   - Dubbo attachment `userId`
3. Gateway is the only component that validates JWT and injects user headers.
4. Business services must trust gateway-injected user context and must not re-parse JWT.
5. Service-to-service identity propagation through Dubbo must use `x-user-id` only.

## Propagation Flow

1. Client calls gateway with `Authorization: Bearer <token>`.
2. Gateway validates token via `auth-service`.
3. Gateway injects canonical headers (`x-user-*`) into downstream HTTP requests.
4. `GatewayUserContextFilter` maps headers to request attributes and `UserHolder`.
5. `UserContextFilter` maps `UserHolder` to Dubbo attachment `x-user-id` for internal RPC.

## Migration Policy

- Legacy keys are removed from active code paths.
- Any new module must follow this contract from day one.
- CI should reject new code introducing legacy key names.

## Validation Checklist

- [ ] Gateway injects only `x-user-*` headers
- [ ] Controllers use `@RequestHeader("x-user-id")` or `@RequestAttribute("userId")`
- [ ] Dubbo provider/consumer uses only `x-user-id` attachment
- [ ] No `X-User-*` or `userId` attachment fallback remains
