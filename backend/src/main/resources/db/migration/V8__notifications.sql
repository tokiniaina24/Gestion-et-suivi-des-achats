-- ============================================================
-- V8 — Notifications in-app (S10)
-- ============================================================

create table notifications (
    id         uuid primary key default gen_random_uuid(),
    user_id    uuid not null references users(id) on delete cascade,
    type       varchar(40)  not null,
    title      varchar(160) not null,
    message    varchar(500),
    link       varchar(300),
    read_at    timestamptz,
    created_at timestamptz not null default now()
);
create index idx_notif_user_unread on notifications(user_id, created_at desc) where read_at is null;
create index idx_notif_user on notifications(user_id, created_at desc);
