-- Draft migration script (PostgreSQL)
-- Purpose: retire legacy auth_schema.users after cutover stabilization
-- IMPORTANT: run only after at least 1 full release cycle of stable production traffic

-- Step 1: backup legacy table
create table if not exists auth_schema.users_legacy_backup as
select * from auth_schema.users;

-- Step 2: optional read-only compatibility view (if needed by old SQL tools)
-- drop view if exists auth_schema.users;
-- create view auth_schema.users as
-- select
--   u.id,
--   u.username,
--   a.password_hash as password,
--   u.email,
--   u.phone_number,
--   u.role,
--   u.avatar_url,
--   u.department_id,
--   u.is_active,
--   u.created_at,
--   u.updated_at
-- from user_schema.users u
-- left join auth_schema.auth_accounts a on a.user_id = u.id;

-- Step 3: hard decommission (choose one path after verification)
-- Path A: rename legacy table (recommended first)
alter table if exists auth_schema.users rename to users_legacy;

-- Path B: drop legacy table (only when fully confirmed)
-- drop table if exists auth_schema.users;
