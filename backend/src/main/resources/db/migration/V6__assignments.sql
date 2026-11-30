-- ============================================================
-- V6 — Affectations / inventaire (S8)
-- ============================================================

create table assignments (
    id                uuid primary key default gen_random_uuid(),
    order_line_id     uuid references purchase_order_lines(id),
    reception_line_id uuid references reception_lines(id),
    asset_name        varchar(200) not null,
    inventory_number  varchar(40)  not null,
    user_id           uuid references users(id),
    service_id        uuid references services(id),
    agency_id         uuid references agencies(id),
    assigned_on       date        not null default current_date,
    assigned_by       uuid        not null references users(id),
    condition         varchar(15) not null default 'NEUF',
    status            varchar(12) not null default 'ACTIVE',
    released_on       date,
    notes             text,
    created_at        timestamptz not null default now(),
    updated_at        timestamptz,
    constraint ck_as_status check (status in ('ACTIVE','REVOQUEE','RETOURNEE')),
    constraint ck_as_condition check (condition in ('NEUF','BON','ENDOMMAGE','DEFECTUEUX'))
);
create unique index ux_assignment_inventory on assignments(inventory_number) where status = 'ACTIVE';
create index idx_as_user        on assignments(user_id);
create index idx_as_service     on assignments(service_id);
create index idx_as_agency      on assignments(agency_id);
create index idx_as_reception   on assignments(reception_line_id);
create index idx_as_status      on assignments(status);
