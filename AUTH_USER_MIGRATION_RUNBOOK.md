# Auth/User 单一用户真源迁移 Runbook

## 目标

将用户主数据唯一归属到 `user_schema.users`，`auth-service` 仅保留认证域数据，消除 `auth_schema.users` 与 `user_schema.users` 双写/不一致问题。

## 迁移范围

- 保留（真源）：`user_schema.users`
- 新增（认证域）：
  - `auth_schema.auth_accounts`
  - `auth_schema.refresh_tokens`
  - `auth_schema.login_audit`
  - `auth_schema.token_blacklist`（可选，若 Redis 可替代）
- 退役：`auth_schema.users`（先只读归档，再删除）

## 前置检查（必须）

1. 应用版本检查
   - `auth-service` 已切换为通过 `user-service` 获取认证用户信息（当前版本已完成）。
2. 数据完整性检查

```sql
-- user_schema.users 基础检查
select count(*) as user_total from user_schema.users;

-- 唯一性检查
select username, count(*) c from user_schema.users group by username having count(*) > 1;
select phone_number, count(*) c from user_schema.users where phone_number is not null group by phone_number having count(*) > 1;

-- 密码缺失检查
select count(*) as missing_pwd from user_schema.users where password is null or length(trim(password)) = 0;
```

3. 回滚基线
   - 备份 `auth_schema.users`
   - 备份 `auth_schema` 全量结构与数据

## 执行顺序（建议）

1. 开启 Flyway 开关（仅在执行迁移窗口）：
   - 设置环境变量 `AUTH_FLYWAY_ENABLED=true`
2. 执行建表脚本（自动）：
   - [auth-service/src/main/resources/db/migration/V1__create_auth_domain_tables.sql](auth-service/src/main/resources/db/migration/V1__create_auth_domain_tables.sql)
3. 执行回填脚本（自动）：
   - [auth-service/src/main/resources/db/migration/V2__backfill_auth_accounts_from_user_schema.sql](auth-service/src/main/resources/db/migration/V2__backfill_auth_accounts_from_user_schema.sql)
4. 迁移完成后立即关闭开关：
   - 设置环境变量 `AUTH_FLYWAY_ENABLED=false`
5. 联调验证（见下文）
6. 观察稳定后执行退役脚本（手工）：
   - [auth-service/src/main/resources/db/manual/V3__decommission_legacy_auth_users.sql](auth-service/src/main/resources/db/manual/V3__decommission_legacy_auth_users.sql)

## 联调验证清单

- 登录：`/api/auth/token` 成功（用户名/手机号都可）
- 刷新 token：`/api/auth/refresh` 成功
- 鉴权校验：`/api/auth/validate` 成功
- 用户资料：`/api/users/profile` 能通过 `x-user-id` 查到
- 禁用用户后：`auth/validate` 应返回禁用错误

## 对账 SQL（迁移后）

```sql
-- user 表与 auth_accounts 主键数量对比
select
  (select count(*) from user_schema.users) as user_count,
  (select count(*) from auth_schema.auth_accounts) as auth_account_count;

-- 查找缺失账户
select u.id
from user_schema.users u
left join auth_schema.auth_accounts a on a.user_id = u.id
where a.user_id is null;
```

## 回滚方案

### 场景 A：切流后发现登录异常

1. 暂停新流量（网关限流或灰度回退）
2. 回滚应用到上一版本（auth 从旧逻辑读取）
3. 保留新增表不删（避免二次损失）
4. 用备份恢复 `auth_schema.users`

### 场景 B：数据回填异常

1. 截断（或删除）`auth_schema.auth_accounts` 异常批次
2. 修正清洗脚本后重新执行 V2

## 备注

- `V1/V2` 已接入 auth-service Flyway 自动目录，受 `AUTH_FLYWAY_ENABLED` 控制。
- `V3` 为手工脚本，故意不放在自动迁移目录，避免误执行。
- 生产建议先在同版本影子库演练并记录执行耗时与锁等待。
