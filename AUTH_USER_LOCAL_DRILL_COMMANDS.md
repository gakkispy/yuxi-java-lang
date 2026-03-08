# Auth/User 迁移本地演练命令清单（PowerShell）

## 1) 进入项目根目录

```powershell
Set-Location C:\Users\yjrc\Code\java\yuxi-java-lang
```

## 2) 检查并释放 auth 端口（8081）

```powershell
Get-NetTCPConnection -LocalPort 8081 -State Listen | Select-Object LocalAddress,LocalPort,OwningProcess
Get-Process -Id <PID>
Stop-Process -Id <PID> -Force
```

## 3) 先做编译校验

```powershell
mvn -pl yuxi-api,user-service,auth-service -DskipTests compile
```

## 4) 开启 Flyway 执行迁移（仅演练窗口）

```powershell
$env:AUTH_FLYWAY_ENABLED = 'true'
```

## 5) 启动 user-service（作为用户真源）

```powershell
mvn -pl user-service spring-boot:run
```

> 建议在第二个终端启动 auth-service。

## 6) 启动 auth-service（触发 V1/V2 自动迁移）

```powershell
mvn -pl auth-service spring-boot:run
```

## 7) 迁移结果核验 SQL

```sql
select version, description, success, installed_on
from auth_schema.flyway_schema_history
order by installed_rank;

select count(*) as auth_accounts_count from auth_schema.auth_accounts;
select count(*) as user_count from user_schema.users;

select u.id
from user_schema.users u
left join auth_schema.auth_accounts a on a.user_id = u.id
where a.user_id is null;
```

## 8) API 冒烟验证

- 登录：`POST /api/auth/token`
- 验签：`GET /api/auth/validate`
- 用户资料：`GET /api/users/profile`

## 9) 关闭 Flyway 开关（演练结束后）

```powershell
$env:AUTH_FLYWAY_ENABLED = 'false'
```

## 10) 手工退役脚本（仅稳定后执行）

脚本路径：
- `auth-service/src/main/resources/db/manual/V3__decommission_legacy_auth_users.sql`

执行建议：
1. 先备份 `auth_schema.users`
2. 在低峰窗口执行
3. 执行后立即做登录与验签回归
