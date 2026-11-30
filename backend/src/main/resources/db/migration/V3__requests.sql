-- ============================================================================
-- V3 — Demandes d'achat, validations, numérotation, journal d'audit
-- ============================================================================

create table workflow_rules (
    id          uuid primary key default gen_random_uuid(),
    min_amount  numeric(15,2) not null default 0,
    max_amount  numeric(15,2),
    levels      int           not null default 1,
    active      boolean       not null default true,
    constraint ck_wr_levels check (levels between 1 and 3)
);

insert into workflow_rules (min_amount, max_amount, levels) values
    (0,        5000000, 1),
    (5000000,  null,    2);

create table number_sequences (
    document_type varchar(20) not null,
    year          int         not null,
    last_value    bigint      not null default 0,
    primary key (document_type, year)
);

create table purchase_requests (
    id               uuid primary key default gen_random_uuid(),
    request_number   varchar(20) unique,
    request_date     date          not null default current_date,
    requester_id     uuid          not null references users(id),
    service_id       uuid references services(id),
    agency_id        uuid references agencies(id),
    category_id      uuid references categories(id),
    subject          varchar(200)  not null,
    justification    text          not null,
    estimated_budget numeric(15,2) not null,
    priority         varchar(10)   not null default 'NORMALE',
    status           varchar(30)   not null default 'BROUILLON',
    rejection_reason text,
    submitted_at     timestamptz,
    validated_at     timestamptz,
    rejected_at      timestamptz,
    closed_at        timestamptz,
    created_by       uuid references users(id),
    created_at       timestamptz   not null default now(),
    updated_at       timestamptz,
    version          bigint        not null default 0,
    deleted_at       timestamptz,
    constraint ck_pr_priority check (priority in ('BASSE','NORMALE','HAUTE','URGENTE')),
    constraint ck_pr_status check (status in (
        'BROUILLON','SOUMISE','EN_ATTENTE_VALIDATION','VALIDEE','REJETEE',
        'CONSULTATION_FOURNISSEURS','DEVIS_RECUS','FOURNISSEUR_RETENU',
        'COMMANDE_PASSEE','RECEPTIONNEE','AFFECTEE','CLOTUREE','ANNULEE')),
    constraint ck_pr_budget check (estimated_budget >= 0)
);

create index idx_pr_status      on purchase_requests(status);
create index idx_pr_requester   on purchase_requests(requester_id);
create index idx_pr_agency_date on purchase_requests(agency_id, request_date desc);
create index idx_pr_service     on purchase_requests(service_id);
create index idx_pr_submitted   on purchase_requests(submitted_at desc) where submitted_at is not null;
create index idx_pr_number      on purchase_requests(request_number);

create table purchase_request_lines (
    id              uuid primary key default gen_random_uuid(),
    request_id      uuid not null references purchase_requests(id) on delete cascade,
    line_no         int  not null,
    item_id         uuid references items(id),
    designation     varchar(200)  not null,
    quantity        numeric(12,2) not null,
    unit            varchar(20)   not null default 'UNITE',
    characteristics varchar(500),
    estimated_price numeric(15,2),
    constraint ck_prl_qty check (quantity > 0),
    unique (request_id, line_no)
);
create index idx_prl_request on purchase_request_lines(request_id);
create index idx_prl_item    on purchase_request_lines(item_id);

create table approvals (
    id          uuid primary key default gen_random_uuid(),
    request_id  uuid not null references purchase_requests(id) on delete cascade,
    level       int  not null,
    approver_id uuid references users(id),
    decision    varchar(20) not null default 'EN_ATTENTE',
    comment     text,
    decided_at  timestamptz,
    created_at  timestamptz not null default now(),
    constraint ck_ap_decision check (decision in ('EN_ATTENTE','APPROUVE','REJETE')),
    constraint uq_approval_level unique (request_id, level)
);
create index idx_approvals_pending on approvals(approver_id, decision) where decision = 'EN_ATTENTE';
create index idx_approvals_request on approvals(request_id);

create table audit_log (
    id            bigserial primary key,
    entity_type   varchar(30) not null,
    entity_id     uuid        not null,
    action        varchar(50) not null,
    status_before varchar(30),
    status_after  varchar(30),
    actor_id      uuid references users(id),
    payload       jsonb,
    created_at    timestamptz not null default now()
);
create index idx_audit_entity on audit_log(entity_type, entity_id, created_at desc);
create index idx_audit_actor  on audit_log(actor_id, created_at desc);
create index idx_audit_date   on audit_log(created_at desc);
