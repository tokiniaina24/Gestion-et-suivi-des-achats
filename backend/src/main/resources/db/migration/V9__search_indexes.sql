-- ============================================================
-- V9 — Index de recherche plein texte (S11, mesure de performance)
-- Recherche `?q=` = LIKE '%…%' : sans trigram, PostgreSQL fait un seq scan.
-- ============================================================

create extension if not exists pg_trgm;

create index if not exists idx_pr_subject_trgm
    on purchase_requests using gin (lower(subject) gin_trgm_ops);

create index if not exists idx_pr_number_trgm
    on purchase_requests using gin (lower(request_number) gin_trgm_ops);

create index if not exists idx_documents_entity_created
    on documents (entity_type, entity_id, created_at desc)
    where deleted_at is null;
