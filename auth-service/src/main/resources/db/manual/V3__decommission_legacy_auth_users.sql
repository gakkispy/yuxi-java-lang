-- Manual SQL (do NOT run automatically via Flyway)
-- Decommission legacy auth_schema.users table after cutover stabilization

create table if not exists auth_schema.users_legacy_backup as
select * from auth_schema.users;

alter table if exists auth_schema.users rename to users_legacy;
