-- Draft migration script (PostgreSQL)
-- Purpose: create auth domain tables and supporting objects

create schema if not exists auth_schema;

create table if not exists auth_schema.auth_accounts (
    user_id integer primary key,
    password_hash varchar(255) not null,
    password_updated_at timestamp,
    mfa_enabled boolean not null default false,
    failed_attempts integer not null default 0,
    locked_until timestamp,
    created_at timestamp not null default now(),
    updated_at timestamp not null default now()
);

create table if not exists auth_schema.refresh_tokens (
    jti varchar(128) primary key,
    user_id integer not null,
    issued_at timestamp not null default now(),
    expires_at timestamp not null,
    revoked boolean not null default false,
    revoked_at timestamp,
    created_at timestamp not null default now(),
    updated_at timestamp not null default now()
);

create table if not exists auth_schema.login_audit (
    id bigserial primary key,
    user_id integer,
    login_id varchar(100),
    success boolean not null,
    reason varchar(255),
    ip varchar(64),
    user_agent text,
    created_at timestamp not null default now()
);

create table if not exists auth_schema.token_blacklist (
    token_hash varchar(128) primary key,
    user_id integer,
    expires_at timestamp not null,
    created_at timestamp not null default now()
);

create index if not exists idx_auth_accounts_locked_until on auth_schema.auth_accounts (locked_until);
create index if not exists idx_refresh_tokens_user_id on auth_schema.refresh_tokens (user_id);
create index if not exists idx_refresh_tokens_expires_at on auth_schema.refresh_tokens (expires_at);
create index if not exists idx_login_audit_user_id on auth_schema.login_audit (user_id);
create index if not exists idx_login_audit_created_at on auth_schema.login_audit (created_at);
create index if not exists idx_token_blacklist_expires_at on auth_schema.token_blacklist (expires_at);

create or replace function auth_schema.set_updated_at()
returns trigger as $$
begin
  new.updated_at = now();
  return new;
end;
$$ language plpgsql;

drop trigger if exists trg_auth_accounts_updated_at on auth_schema.auth_accounts;
create trigger trg_auth_accounts_updated_at
before update on auth_schema.auth_accounts
for each row execute procedure auth_schema.set_updated_at();

drop trigger if exists trg_refresh_tokens_updated_at on auth_schema.refresh_tokens;
create trigger trg_refresh_tokens_updated_at
before update on auth_schema.refresh_tokens
for each row execute procedure auth_schema.set_updated_at();
