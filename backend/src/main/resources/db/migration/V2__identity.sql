-- ============================================================================
-- V2 — Identité : comptes, rôles multiples, sessions
-- ============================================================================

create table users (
    id                    uuid primary key default gen_random_uuid(),
    employee_number       varchar(30)  not null unique,
    first_name            varchar(80)  not null,
    last_name             varchar(80)  not null,
    email                 varchar(160) not null,
    phone                 varchar(30),
    password_hash         varchar(100) not null,
    agency_id             uuid references agencies(id),
    service_id            uuid references services(id),
    active                boolean      not null default true,
    must_change_password  boolean      not null default true,
    failed_attempts       int          not null default 0,
    locked_until          timestamptz,
    last_login_at         timestamptz,
    created_at            timestamptz  not null default now(),
    updated_at            timestamptz,
    deleted_at            timestamptz
);

create unique index ux_users_email_lower on users (lower(email)) where deleted_at is null;
create index idx_users_agency  on users(agency_id);
create index idx_users_service on users(service_id);
create index idx_users_active  on users(active);

create table user_roles (
    user_id uuid not null references users(id) on delete cascade,
    role_id uuid not null references roles(id),
    primary key (user_id, role_id)
);

create table refresh_tokens (
    id          uuid primary key default gen_random_uuid(),
    user_id     uuid        not null references users(id) on delete cascade,
    token_hash  varchar(64) not null unique,
    expires_at  timestamptz not null,
    revoked_at  timestamptz,
    user_agent  varchar(255),
    ip_address  varchar(45),
    created_at  timestamptz not null default now()
);

create index idx_refresh_tokens_user on refresh_tokens(user_id) where revoked_at is null;
