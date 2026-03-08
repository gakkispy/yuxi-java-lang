-- Flyway migration for auth-service (PostgreSQL)
-- Backfill auth accounts from user schema source-of-truth

insert into auth_schema.auth_accounts (
    user_id,
    password_hash,
    password_updated_at,
    mfa_enabled,
    failed_attempts,
    locked_until,
    created_at,
    updated_at
)
select
    u.id as user_id,
    u.password as password_hash,
    null as password_updated_at,
    false as mfa_enabled,
    0 as failed_attempts,
    null as locked_until,
    coalesce(u.created_at, now()) as created_at,
    coalesce(u.updated_at, now()) as updated_at
from user_schema.users u
on conflict (user_id) do update
set
    password_hash = excluded.password_hash,
    updated_at = now();
