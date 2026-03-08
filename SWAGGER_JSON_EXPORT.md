# Swagger JSON 导出清单（用户体系 + 系统信息）

> 用于 API 工具导入。建议先启动 `auth-service`、`user-service`、`system-service`、`gateway-service`。

## 一、推荐导入源（服务直连）

- auth-service: `http://localhost:8081/v3/api-docs`
- user-service: `http://localhost:8082/v3/api-docs`
- system-service: `http://localhost:8086/v3/api-docs`

说明：当前网关路由仅代理 `/api/**` 业务路径，未代理 `/v3/api-docs`，因此 Swagger 建议走服务直连端口。

## 二、导出为本地 swagger.json（PowerShell）

```powershell
New-Item -ItemType Directory -Force -Path .\api-docs | Out-Null

Invoke-WebRequest "http://localhost:8081/v3/api-docs" -OutFile ".\api-docs\auth-service.swagger.json"
Invoke-WebRequest "http://localhost:8082/v3/api-docs" -OutFile ".\api-docs\user-service.swagger.json"
Invoke-WebRequest "http://localhost:8086/v3/api-docs" -OutFile ".\api-docs\system-service.swagger.json"
```

## 三、快速可用性检查

```powershell
Invoke-RestMethod "http://localhost:8081/v3/api-docs" | Select-Object openapi, info
Invoke-RestMethod "http://localhost:8082/v3/api-docs" | Select-Object openapi, info
Invoke-RestMethod "http://localhost:8086/v3/api-docs" | Select-Object openapi, info
```

## 四、与本轮测试计划的关系

- 用户体系验证：`auth-service` + `user-service`
- 系统信息验证：`system-service`
- 对应测试顺序见：`NON_AI_BASE_API_TEST_PLAN.md`
