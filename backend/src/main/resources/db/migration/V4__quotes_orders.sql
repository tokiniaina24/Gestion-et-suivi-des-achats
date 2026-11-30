-- ============================================================================
-- V4 — Devis fournisseurs et commandes
-- ============================================================================

create table quotes (
    id              uuid primary key default gen_random_uuid(),
    request_id      uuid not null references purchase_requests(id),
    supplier_id     uuid not null references suppliers(id),
    amount          numeric(15,2) not null,
    lead_time_days  int           not null default 0,
    received_on     date          not null default current_date,
    valid_until     date,
    status          varchar(15)   not null default 'RECU',
    comment         text,
    created_by      uuid references users(id),
    created_at      timestamptz   not null default now(),
    updated_at      timestamptz,
    constraint ck_quote_status check (status in ('RECU','RETENU','ECARTE','EXPIRE')),
    constraint ck_quote_amount check (amount > 0),
    constraint ck_quote_lead   check (lead_time_days >= 0),
    constraint uq_quote_supplier unique (request_id, supplier_id)
);
create unique index ux_quote_retained on quotes(request_id) where status = 'RETENU';
create index idx_quotes_request  on quotes(request_id);
create index idx_quotes_supplier on quotes(supplier_id);

create table purchase_orders (
    id                  uuid primary key default gen_random_uuid(),
    order_number        varchar(20) not null unique,
    request_id          uuid        not null references purchase_requests(id),
    quote_id            uuid        not null unique references quotes(id),
    supplier_id         uuid        not null references suppliers(id),
    order_date          date        not null default current_date,
    total_amount        numeric(15,2) not null,
    expected_delivery   date,
    status              varchar(25) not null default 'PREPAREE',
    sent_at             timestamptz,
    confirmed_at        timestamptz,
    delivered_at        timestamptz,
    closed_at           timestamptz,
    created_by          uuid references users(id),
    created_at          timestamptz not null default now(),
    updated_at          timestamptz,
    version             bigint      not null default 0,
    constraint ck_po_status check (status in (
        'PREPAREE','ENVOYEE','CONFIRMEE','LIVREE_PARTIELLEMENT','LIVREE','CLOTUREE','ANNULEE')),
    constraint ck_po_total check (total_amount >= 0)
);
create index idx_po_status   on purchase_orders(status);
create index idx_po_supplier on purchase_orders(supplier_id);
create index idx_po_request  on purchase_orders(request_id);
create index idx_po_date     on purchase_orders(order_date desc);

create table purchase_order_lines (
    id               uuid primary key default gen_random_uuid(),
    order_id         uuid not null references purchase_orders(id) on delete cascade,
    line_no          int  not null,
    request_line_id  uuid references purchase_request_lines(id),
    item_id          uuid references items(id),
    designation      varchar(200)  not null,
    quantity         numeric(12,2) not null,
    unit             varchar(20)   not null default 'UNITE',
    unit_price       numeric(15,2) not null,
    line_amount      numeric(15,2) not null,
    constraint ck_pol_qty   check (quantity > 0),
    constraint ck_pol_price check (unit_price >= 0),
    unique (order_id, line_no)
);
create index idx_pol_order on purchase_order_lines(order_id);
