# Non-AI 基础接口测试计划（Gateway 优先）

## 目标范围

本轮仅覆盖 **非 AI 基础能力**，不测 Agent 推理、RAG、MCP、评测执行。

覆盖模块：

- `auth-service`
- `user-service`
- `system-service`
- `chat-service`（仅会话/历史基础接口）
- `knowledge-service`（仅基础 CRUD/文件元数据，不触发 AI 处理）

---

## 前置条件

1. `gateway-service` 已启动（建议端口 `8000`）。
2. 基础依赖已启动：`postgres`、`nacos`。
3. 业务服务已注册到 Nacos 并处于可用状态。
4. 所有请求统一走网关地址：`http://localhost:8000`。

---

## 统一约定

- 客户端只传 `Authorization: Bearer <token>`。
- 不直接传用户上下文头，由网关注入 `x-user-id/x-user-role/x-user-name`。
- 统一断言响应结构：
	- `code == 200` 表示业务成功
	- 失败时 `code != 200` 且 `message` 可读

---

## 测试顺序（建议，先用户体系与系统信息）

### 1) 网关与系统健康（先确认链路）

1. `GET /actuator/health`（网关本身）
2. `GET /api/system/health`（路由到 system-service）

通过标准：
- HTTP 200
- 返回体包含健康状态字段

### 2) 用户体系：认证基础链路（优先）

1. `GET /api/auth/check-first-run`
2. `POST /api/auth/token`（获取 token）
3. `GET /api/auth/me`（带 token）

通过标准：
- 登录成功返回 token
- `me` 返回当前用户信息

### 3) 用户体系：用户基础接口（优先）

1. `GET /api/users/profile`
2. `PUT /api/users/profile`

通过标准：
- 能读取、更新当前用户资料
- 无需客户端传 `x-user-id`

### 4) 系统信息：系统配置与健康接口（优先）

1. `GET /api/system/config?category=model`
2. `PUT /api/system/config?category=model`
3. `GET /api/system/health`
4. `GET /api/system/statistics`

通过标准：
- 可读写配置
- 权限校验行为正确（普通用户/管理员）

### 5) Chat 非 AI 基础能力（次优先）

1. `POST /api/chat/sessions`
2. `GET /api/chat/sessions`
3. `GET /api/chat/sessions/{sessionId}`
4. `GET /api/chat/sessions/{sessionId}/history`
5. `DELETE /api/chat/sessions/{sessionId}`

通过标准：
- 会话 CRUD 正常
- 历史接口可返回空数组或已存在消息

### 6) Knowledge 基础能力（非 AI，次优先）

1. 知识库创建/列表/详情/更新/删除
2. 文件列表与元数据接口（不触发向量化、评测等）

通过标准：
- CRUD 全链路成功
- 错误参数返回可预期错误码

---

## 冒烟命令示例（PowerShell）

```powershell
$BASE = "http://localhost:8000"

# 1) first-run
Invoke-RestMethod "$BASE/api/auth/check-first-run" -Method GET

# 2) login
$loginBody = @{ username = "admin"; password = "your_password" } | ConvertTo-Json
$loginResp = Invoke-RestMethod "$BASE/api/auth/token" -Method POST -ContentType "application/json" -Body $loginBody
$token = $loginResp.data.accessToken

$headers = @{ Authorization = "Bearer $token" }

# 3) me
Invoke-RestMethod "$BASE/api/auth/me" -Method GET -Headers $headers

# 4) profile
Invoke-RestMethod "$BASE/api/users/profile" -Method GET -Headers $headers
```

---

## 失败排查建议

- 网关返回 `401`：检查 token 是否有效、白名单是否误配置。
- 网关返回 `502/503`：检查目标服务是否启动并注册到 Nacos。
- 下游返回 `400/422`：优先检查请求体字段与必填参数。
- 会话相关失败：检查 `chat-service` 的数据库连接与 schema。

---

## 本轮产出建议

完成测试后建议记录：

- 用例名
- 请求参数摘要
- 期望结果
- 实际结果
- 失败日志链接/截图

用于下一轮 AI 接口测试的基线对照。
