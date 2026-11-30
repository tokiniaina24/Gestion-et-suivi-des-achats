-- ============================================================
-- V7 — Documents (S9)
-- ============================================================

create table documents (
    id            uuid primary key default gen_random_uuid(),
    entity_type   varchar(20) not null,
    entity_id     uuid        not null,
    doc_type      varchar(20) not null,
    original_name varchar(255) not null,
    mime_type     varchar(100) not null,
    size_bytes    bigint      not null,
    storage_key   varchar(300) not null unique,
    checksum      varchar(64),
    uploaded_by   uuid references users(id),
    created_at    timestamptz not null default now(),
    deleted_at    timestamptz,
    constraint ck_doc_entity check (entity_type in ('DEMANDE','DEVIS','COMMANDE','RECEPTION','AFFECTATION')),
    constraint ck_doc_type   check (doc_type in ('DEMANDE','DEVIS','BON_COMMANDE','FACTURE','BON_LIVRAISON','PV_RECEPTION','AUTRE'))
);
create index idx_documents_entity on documents(entity_type, entity_id) where deleted_at is null;
