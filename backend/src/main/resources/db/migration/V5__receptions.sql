-- ============================================================
-- V5 — Réceptions (S7)
-- Les affectations (parc) arrivent en V6 avec les documents.
-- ============================================================

create table receptions (
    id               uuid primary key default gen_random_uuid(),
    reception_number varchar(20) not null unique,          -- BR-AAAA-NNNN
    order_id         uuid not null references purchase_orders(id) on delete cascade,
    reception_date   date not null default current_date,
    received_by      uuid not null references users(id),
    delivery_note_no varchar(60),
    observations     text,
    status           varchar(12) not null default 'PARTIELLE',
    cancelled_at     timestamptz,
    cancelled_by     uuid references users(id),
    cancel_reason    text,
    created_at       timestamptz not null default now(),
    version          bigint not null default 0,
    constraint ck_rec_status check (status in ('PARTIELLE','COMPLETE','ANNULEE'))
);
create index idx_rec_order on receptions(order_id);
create index idx_rec_date  on receptions(reception_date desc);

create table reception_lines (
    id                uuid primary key default gen_random_uuid(),
    reception_id      uuid not null references receptions(id) on delete cascade,
    order_line_id     uuid not null references purchase_order_lines(id),
    quantity_received numeric(12,2) not null,
    condition         varchar(15) not null default 'NEUF',
    observations      text,
    constraint ck_rl_qty check (quantity_received > 0),
    constraint ck_rl_condition check (condition in ('NEUF','BON','ENDOMMAGE','DEFECTUEUX'))
);
create index idx_rl_reception on reception_lines(reception_id);
create index idx_rl_orderline on reception_lines(order_line_id);
