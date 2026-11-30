-- ============================================================================
-- V10 — Paramétrage applicatif (FR-AD1)
-- Les valeurs sont lues à chaque appel : un changement s'applique sans redémarrage.
-- ============================================================================

create table app_settings (
    key         varchar(100) primary key,
    value       varchar(500) not null,
    value_type  varchar(20)  not null default 'STRING',
    category    varchar(40)  not null,
    label       varchar(150) not null,
    description varchar(400),
    position    int          not null default 0,
    updated_at  timestamptz  not null default now(),
    updated_by  uuid references users(id),
    constraint ck_settings_type check (value_type in ('STRING','NUMBER','BOOLEAN'))
);

insert into app_settings (key, value, value_type, category, label, description, position) values
    ('workflow.single_level_max_amount', '5000000', 'NUMBER', 'WORKFLOW',
     'Seuil du premier niveau',
     'Montant estimatif jusqu''auquel une seule validation est exigée (MGA).', 1),
    ('workflow.levels_above_threshold', '2', 'NUMBER', 'WORKFLOW',
     'Niveaux au-delà du seuil',
     'Nombre de validations exigées au-delà du seuil (1 à 3).', 2),
    ('notifications.in_app_enabled', 'true', 'BOOLEAN', 'NOTIFICATIONS',
     'Notifications in-app',
     'Émet une notification aux utilisateurs concernés à chaque étape du parcours.', 1),
    ('documents.max_size_mb', '10', 'NUMBER', 'DOCUMENTS',
     'Taille maximale d''un fichier',
     'Plafond en Mo appliqué aux pièces jointes (1 à 50).', 1);

-- Le seuil de validation quitte workflow_rules : app_settings devient la seule source.
drop table workflow_rules;
