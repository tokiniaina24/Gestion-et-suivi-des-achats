# 04 — Modèle de données

## 4.1 Principes

- PostgreSQL ≥ 16, base `projet_gest`.
- Clés primaires **UUID** (`gen_random_uuid()`), jamais exposées en séquence.
- Colonnes en `snake_case`, tables au pluriel, en anglais (le code et l'API sont en anglais, l'interface en français).
- Montants : `numeric(15,2)` ; quantités : `numeric(12,2)` (autorise les demi-journées, mètres, lots).
- Horodatages : `timestamptz`, défaut `now()`.
- Suppression logique `deleted_at timestamptz` sur les référentiels ; pas de suppression des pièces comptables.
- Verrouillage optimiste : colonne `version bigint` sur les agrégats modifiables (demandes, commandes, réceptions).
- Énumérations en `varchar` + `check` (pas de type `enum` PostgreSQL : migrations plus simples, mapping JPA identique).
- Migrations Flyway (un fichier par domaine, jamais réécrits après application) :

| Version | Fichier | Contenu |
| --- | --- | --- |
| V1 | `V1__reference.sql` | `agencies`, `services`, `roles`, `categories`, `items`, `suppliers`, `supplier_categories` + données de référence (5 rôles, 2 agences, 4 services, 4 catégories, 27 articles, 3 fournisseurs) |
| V2 | `V2__identity.sql` | `users`, `user_roles`, `refresh_tokens` |
| V3 | `V3__requests.sql` | `purchase_requests`, `purchase_request_lines`, `approvals`, `number_sequences`, `workflow_rules`, `audit_log` |
| V4 | `V4__quotes_orders.sql` | `quotes`, `purchase_orders`, `purchase_order_lines` |
| V5 | `V5__receptions.sql` | `receptions`, `reception_lines` (les `assignments` passent en V6) |
| V6 | `V6__assignments.sql` | `assignments` |
| V7 | `V7__documents.sql` | `documents` |
| V8 | `V8__notifications.sql` | `notifications` |
| V9 | `V9__search_indexes.sql` | index trigram de recherche (aucune table) |
| V10 | `V10__settings.sql` | `app_settings` (paramétrage) ; `workflow_rules` est supprimée, son seuil migre dans `app_settings` |

`ddl-auto=validate` : toute divergence entre entités JPA et schéma fait échouer le démarrage.

## 4.2 Correspondance avec le brief (§17)

| Brief | Nom retenu | Commentaire |
| --- | --- | --- |
| `users` | `users` | + table de jointure `user_roles` |
| `roles` | `roles` | |
| `agences` | `agencies` | Nom anglais, même contenu |
| `validations` | `approvals` | Une ligne par décision et par niveau |
| `devis` | `quotes` | |
| `commandes` | `purchase_orders` | |
| `commande_details` | `purchase_order_lines` | |
| `receptions` | `receptions` | |
| `reception_details` | `reception_lines` | |
| `affectations` | `assignments` | |
| `documents` | `documents` | Polymorphe (entité + identifiant) |
| `historique` | `audit_log` | |
| `notifications` | `notifications` | |
| — (ajouts) | `services`, `categories`, `items`, `suppliers`, `supplier_categories`, `purchase_requests`, `purchase_request_lines`, `number_sequences`, `refresh_tokens`, `workflow_rules`, `settings` | Nécessaires au fonctionnement décrit dans le brief |

## 4.3 Vue d'ensemble

```
agencies ──┬──< services ──< users >── user_roles >── roles
           │                    │
           └────────────────────┴──< purchase_requests >──< purchase_request_lines >── items >── categories
                                              │
                                              ├──< approvals ── users
                                              ├──< quotes ── suppliers >── supplier_categories >── categories
                                              │        │
                                              │        └──< purchase_orders ──< purchase_order_lines
                                              │                     │
                                              │                     ├──< receptions ──< reception_lines
                                              │                     │         │
                                              │                     │         └──< assignments
                                              │                     │
                                              └─────────────────────┴──< documents (polymorphe)
                                                                      └──< audit_log (polymorphe)
users ──< notifications
users ──< refresh_tokens
number_sequences (par type de document et année)
```

## 4.4 DDL (regroupé, à découper selon le tableau des migrations)

```sql
-- ============================================================
-- Référentiel organisationnel
-- ============================================================

create table agencies (
    id           uuid primary key default gen_random_uuid(),
    code         varchar(20)  not null unique,
    name         varchar(120) not null,
    city         varchar(80),
    active       boolean      not null default true,
    created_at   timestamptz  not null default now(),
    updated_at   timestamptz,
    deleted_at   timestamptz
);

create table services (
    id           uuid primary key default gen_random_uuid(),
    code         varchar(20)  not null unique,
    name         varchar(120) not null,
    agency_id    uuid references agencies(id),
    active       boolean      not null default true,
    created_at   timestamptz  not null default now(),
    updated_at   timestamptz,
    deleted_at   timestamptz
);
create index idx_services_agency on services(agency_id);

create table roles (
    id           uuid primary key default gen_random_uuid(),
    code         varchar(30)  not null unique,
    label        varchar(80)  not null,
    description  varchar(255)
);

-- ============================================================
-- Identité et sécurité
-- ============================================================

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
    token_hash  varchar(64) not null unique,   -- SHA-256 hex
    expires_at  timestamptz not null,
    revoked_at  timestamptz,
    user_agent  varchar(255),
    ip_address  varchar(45),
    created_at  timestamptz not null default now()
);
create index idx_refresh_tokens_user on refresh_tokens(user_id) where revoked_at is null;

-- ============================================================
-- Catalogue
-- ============================================================

create table categories (
    id          uuid primary key default gen_random_uuid(),
    code        varchar(20)  not null unique,
    label       varchar(80)  not null,
    position    int          not null default 0,
    active      boolean      not null default true,
    created_at  timestamptz  not null default now(),
    updated_at  timestamptz,
    deleted_at  timestamptz
);

create table items (
    id           uuid primary key default gen_random_uuid(),
    category_id  uuid        not null references categories(id),
    code         varchar(30) not null unique,
    label        varchar(160) not null,
    unit         varchar(20) not null default 'UNITE',
    active       boolean     not null default true,
    created_at   timestamptz not null default now(),
    updated_at   timestamptz,
    deleted_at   timestamptz,
    constraint ck_items_unit check (unit in ('UNITE','LOT','CARTON','METRE','KG','LITRE'))
);
create index idx_items_category on items(category_id) where deleted_at is null;

create table suppliers (
    id                  uuid primary key default gen_random_uuid(),
    company_name        varchar(160) not null,
    address             varchar(255),
    phone               varchar(30),
    email               varchar(160),
    contact_name        varchar(120),
    identification_no   varchar(40),          -- NIF / STAT
    notes               text,
    active              boolean      not null default true,
    created_at          timestamptz  not null default now(),
    updated_at          timestamptz,
    deleted_at          timestamptz
);
create index idx_suppliers_name on suppliers(lower(company_name));

create table supplier_categories (
    supplier_id uuid not null references suppliers(id) on delete cascade,
    category_id uuid not null references categories(id),
    primary key (supplier_id, category_id)
);

-- ============================================================
-- Demandes d'achat
-- ============================================================

create table purchase_requests (
    id               uuid primary key default gen_random_uuid(),
    request_number   varchar(20) unique,             -- DA-2026-00125, null tant que brouillon
    request_date     date        not null default current_date,
    requester_id     uuid        not null references users(id),
    service_id       uuid        references services(id),
    agency_id        uuid        references agencies(id),
    category_id      uuid        references categories(id),
    subject          varchar(200) not null,
    justification    text         not null,
    estimated_budget numeric(15,2) not null,
    priority         varchar(10)  not null default 'NORMALE',
    status           varchar(30)  not null default 'BROUILLON',
    rejection_reason text,
    submitted_at     timestamptz,
    validated_at     timestamptz,
    rejected_at      timestamptz,
    closed_at        timestamptz,
    created_by       uuid references users(id),
    created_at       timestamptz  not null default now(),
    updated_at       timestamptz,
    version          bigint       not null default 0,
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
    id             uuid primary key default gen_random_uuid(),
    request_id     uuid not null references purchase_requests(id) on delete cascade,
    line_no        int  not null,
    item_id        uuid references items(id),
    designation    varchar(200) not null,
    quantity       numeric(12,2) not null,
    unit           varchar(20)  not null default 'UNITE',
    characteristics varchar(500),
    estimated_price numeric(15,2),
    constraint ck_prl_qty check (quantity > 0),
    unique (request_id, line_no)
);
create index idx_prl_request on purchase_request_lines(request_id);
create index idx_prl_item    on purchase_request_lines(item_id);

-- ============================================================
-- Validation
-- ============================================================

create table approvals (
    id            uuid primary key default gen_random_uuid(),
    request_id    uuid not null references purchase_requests(id),
    level         int  not null,
    approver_id   uuid references users(id),      -- null tant que non décidé
    decision      varchar(20) not null default 'EN_ATTENTE',
    comment       text,
    decided_at    timestamptz,
    created_at    timestamptz not null default now(),
    constraint ck_ap_decision check (decision in ('EN_ATTENTE','APPROUVE','REJETE')),
    constraint uq_approval_level unique (request_id, level)
);
create index idx_approvals_pending on approvals(approver_id, decision) where decision = 'EN_ATTENTE';
create index idx_approvals_request on approvals(request_id);

-- ============================================================
-- Devis
-- ============================================================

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

-- ============================================================
-- Commandes
-- ============================================================

create table purchase_orders (
    id                  uuid primary key default gen_random_uuid(),
    order_number        varchar(20) not null unique,   -- BC-2026-0012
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

-- ============================================================
-- Réceptions
-- ============================================================

create table receptions (
    id            uuid primary key default gen_random_uuid(),
    reception_number varchar(20) not null unique,      -- BR-2026-0007
    order_id      uuid not null references purchase_orders(id),
    reception_date date not null default current_date,
    received_by   uuid not null references users(id),
    delivery_note_no varchar(60),
    observations  text,
    status        varchar(12) not null default 'PARTIELLE',
    cancelled_at  timestamptz,
    cancelled_by  uuid references users(id),
    cancel_reason text,
    created_at    timestamptz not null default now(),
    constraint ck_rec_status check (status in ('PARTIELLE','COMPLETE','ANNULEE'))
);
create index idx_rec_order on receptions(order_id);
create index idx_rec_date  on receptions(reception_date desc);

create table reception_lines (
    id                 uuid primary key default gen_random_uuid(),
    reception_id       uuid not null references receptions(id) on delete cascade,
    order_line_id      uuid not null references purchase_order_lines(id),
    quantity_received  numeric(12,2) not null,
    condition          varchar(15)   not null default 'NEUF',
    observations       text,
    constraint ck_rl_qty check (quantity_received > 0),
    constraint ck_rl_condition check (condition in ('NEUF','BON','ENDOMMAGE','DEFECTUEUX'))
);
create index idx_rl_reception on reception_lines(reception_id);
create index idx_rl_orderline on reception_lines(order_line_id);

-- ============================================================
-- Affectations / inventaire
-- ============================================================

create table assignments (
    id                 uuid primary key default gen_random_uuid(),
    order_line_id      uuid references purchase_order_lines(id),
    reception_line_id  uuid references reception_lines(id),
    asset_name         varchar(200) not null,
    inventory_number   varchar(40)  not null,
    user_id            uuid references users(id),       -- détenteur
    service_id         uuid references services(id),
    agency_id          uuid references agencies(id),
    assigned_on        date        not null default current_date,
    assigned_by        uuid        not null references users(id),
    condition          varchar(15) not null default 'NEUF',
    status             varchar(12) not null default 'ACTIVE',
    released_on        date,
    notes              text,
    created_at         timestamptz not null default now(),
    updated_at         timestamptz,
    constraint ck_as_status check (status in ('ACTIVE','REVOQUEE','RETOURNEE')),
    constraint ck_as_condition check (condition in ('NEUF','BON','ENDOMMAGE','DEFECTUEUX'))
);
create unique index ux_assignment_inventory on assignments(inventory_number) where status = 'ACTIVE';
create index idx_as_user    on assignments(user_id);
create index idx_as_service on assignments(service_id);
create index idx_as_agency  on assignments(agency_id);
create index idx_as_line    on assignments(order_line_id);

-- ============================================================
-- Documents, audit, notifications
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

create table audit_log (
    id            bigserial primary key,
    entity_type   varchar(30) not null,
    entity_id     uuid        not null,
    action        varchar(50) not null,          -- SUBMIT, APPROVE, REJECT, RETENIR_DEVIS, ...
    status_before varchar(30),
    status_after  varchar(30),
    actor_id      uuid references users(id),
    payload       jsonb,
    created_at    timestamptz not null default now()
);
create index idx_audit_entity on audit_log(entity_type, entity_id, created_at desc);
create index idx_audit_actor  on audit_log(actor_id, created_at desc);
create index idx_audit_date   on audit_log(created_at desc);

create table notifications (
    id         uuid primary key default gen_random_uuid(),
    user_id    uuid not null references users(id) on delete cascade,
    type       varchar(40) not null,
    title      varchar(160) not null,
    message    varchar(500),
    link       varchar(300),
    read_at    timestamptz,
    created_at timestamptz not null default now()
);
create index idx_notif_user_unread on notifications(user_id, created_at desc) where read_at is null;

-- ============================================================
-- Numérotation, paramétrage, workflow
-- ============================================================

create table number_sequences (
    document_type varchar(20) not null,           -- DEMANDE, COMMANDE, RECEPTION, INVENTAIRE
    year          int         not null,
    last_value    bigint      not null default 0,
    primary key (document_type, year)
);

create table app_settings (
    key         varchar(100) primary key,          -- workflow.single_level_max_amount, …
    value       varchar(500) not null,
    value_type  varchar(20)  not null,             -- NUMBER, BOOLEAN, STRING
    category    varchar(40)  not null,             -- WORKFLOW, NOTIFICATIONS, DOCUMENTS
    label       varchar(150) not null,
    description varchar(400),
    position    int          not null default 0,
    updated_at  timestamptz  not null default now(),
    updated_by  uuid references users(id)
);
```

Le nombre de niveaux de validation n'est plus une table de règles : `workflow.single_level_max_amount`
borne le premier niveau et `workflow.levels_above_threshold` fixe le nombre de validations au-delà.
`workflow_rules` (V3) est supprimée en V10 après migration de son seuil.

## 4.5 Données de référence (`V1__reference.sql`) et jeu de démonstration (`V8__seed.sql`)

```sql
insert into roles (code, label) values
    ('ADMINISTRATEUR','Administrateur'),
    ('DEMANDEUR','Demandeur'),
    ('RESPONSABLE','Responsable'),
    ('GESTIONNAIRE','Gestionnaire achats'),
    ('AUDITEUR','Auditeur');

insert into categories (code, label, position) values
    ('INFO','Matériel informatique',1),
    ('MOB','Mobilier',2),
    ('FOUR','Fournitures et consommables',3),
    ('AUTRE','Autres équipements',4);

-- §4 du brief, article par article
insert into items (category_id, code, label, unit)
select c.id, v.code, v.label, v.unit
from (values
    ('INFO','INFO-ORD','Ordinateur de bureau','UNITE'),
    ('INFO','INFO-LAP','Ordinateur portable','UNITE'),
    ('INFO','INFO-ECR','Écran','UNITE'),
    ('INFO','INFO-IMP','Imprimante','UNITE'),
    ('INFO','INFO-SCA','Scanner','UNITE'),
    ('INFO','INFO-SRV','Serveur','UNITE'),
    ('INFO','INFO-DIS','Disque SSD/HDD','UNITE'),
    ('INFO','INFO-OND','Onduleur','UNITE'),
    ('INFO','INFO-SWT','Switch','UNITE'),
    ('INFO','INFO-RTR','Routeur','UNITE'),
    ('INFO','INFO-ACC','Accessoires informatiques','UNITE'),
    ('MOB','MOB-BUR','Bureau','UNITE'),
    ('MOB','MOB-CHA','Chaise','UNITE'),
    ('MOB','MOB-FAU','Fauteuil','UNITE'),
    ('MOB','MOB-ARM','Armoire','UNITE'),
    ('MOB','MOB-TAB','Table de réunion','UNITE'),
    ('MOB','MOB-ETA','Étagère','UNITE'),
    ('MOB','MOB-RAN','Meuble de rangement','UNITE'),
    ('FOUR','FOUR-PAP','Papier','CARTON'),
    ('FOUR','FOUR-CAR','Cartouches','UNITE'),
    ('FOUR','FOUR-TON','Toners','UNITE'),
    ('FOUR','FOUR-BUR','Fournitures de bureau','LOT'),
    ('FOUR','FOUR-CAB','Câbles','UNITE'),
    ('FOUR','FOUR-ACC','Accessoires divers','LOT'),
    ('AUTRE','AUT-ELEC','Équipements électriques','UNITE'),
    ('AUTRE','AUT-SEC','Équipements de sécurité','UNITE'),
    ('AUTRE','AUT-TEC','Équipements techniques','UNITE')
) as v(cat, code, label, unit)
join categories c on c.code = v.cat;

insert into agencies (code, name, city) values ('TOL','Agence de Tôlagnaro','Tôlagnaro');
insert into services (code, name) values ('INFO','Informatique'), ('FIN','Finance'), ('ACH','Achats');

insert into workflow_rules (min_amount, max_amount, levels) values
    (0,        5000000, 1),
    (5000000,  null,    2);

insert into settings (key, value, description) values
    ('validation.threshold', '5000000', 'Seuil (Ar) au-delà duquel deux validations sont requises'),
    ('document.max.size.mb', '10', 'Taille maximale d''un fichier téléversé'),
    ('inventory.prefix.INFO', 'INFO', 'Préfixe des numéros d''inventaire informatique'),
    ('inventory.prefix.MOB',  'MOB',  'Préfixe des numéros d''inventaire mobilier');

-- Administrateur initial (mot de passe : Admin@2026 -- à changer à la première connexion)
insert into users (employee_number, first_name, last_name, email, password_hash, must_change_password)
values ('ADM-001','Admin','Système','admin@example.mg',
        '$2a$10$REMPLACER_PAR_UN_HASH_BCRYPT_GENERE_AU_DEMARRAGE', false);
```

> Le hash de l'administrateur est généré par une commande du projet (`PasswordHashCli`) ou un `ApplicationRunner` conditionnel, jamais saisi à la main dans le SQL de production.

## 4.6 Requêtes de référence

**Quantités reçues et restantes par ligne de commande**

```sql
select pol.id,
       pol.quantity                                          as ordered,
       coalesce(sum(rl.quantity_received), 0)                as received,
       pol.quantity - coalesce(sum(rl.quantity_received), 0) as remaining
from purchase_order_lines pol
left join reception_lines rl on rl.order_line_id = pol.id
left join receptions r     on r.id = rl.reception_id and r.cancelled_at is null
where pol.order_id = :orderId
group by pol.id, pol.quantity;
```

**Indicateurs du tableau de bord (périmètre agence + période)**

```sql
select
  count(*) filter (where status in ('SOUMISE','EN_ATTENTE_VALIDATION'))            as pending,
  count(*) filter (where status = 'VALIDEE')                                        as validated,
  count(*) filter (where status = 'REJETEE')                                        as rejected,
  coalesce(sum(estimated_budget) filter (where status in ('VALIDEE','COMMANDE_PASSEE','RECEPTIONNEE','AFFECTEE','CLOTUREE')), 0) as committed_amount
from purchase_requests
where (:agencyId is null or agency_id = :agencyId)
  and request_date between :from and :to;

select c.label,
       coalesce(sum(pol.line_amount), 0) as amount
from purchase_order_lines pol
join purchase_orders po on po.id = pol.order_id
join items i            on i.id = pol.item_id
join categories c       on c.id = i.category_id
where po.status <> 'ANNULEE'
  and po.order_date between :from and :to
  and (:agencyId is null or po.request_id in (select id from purchase_requests where agency_id = :agencyId))
group by c.label
order by amount desc;
```

**Achats par fournisseur / par mois** : même forme, `group by supplier_id` ou `date_trunc('month', po.order_date)`.

## 4.7 Volumétrie et index

| Table | Volume à 3 ans | Index critiques |
| --- | --- | --- |
| `purchase_requests` | 30 000 | `status`, `agency_id + request_date`, `requester_id`, `request_number` |
| `purchase_request_lines` | 90 000 | `request_id` |
| `purchase_order_lines` | 60 000 | `order_id` |
| `reception_lines` | 90 000 | `reception_id`, `order_line_id` |
| `audit_log` | 300 000 | `(entity_type, entity_id, created_at)`, `created_at` |
| `notifications` | 200 000 | index partiel `read_at is null` |

Toute nouvelle colonne filtrée doit être accompagnée de son index dans la même migration.

## 4.8 Intégrité applicative vs base

| Règle | Où | Pourquoi |
| --- | --- | --- |
| Somme des lignes ≤ budget estimatif | Service | Règle métier évolutive (tolérance possible) |
| Un seul devis retenu | Index partiel + service | Garantie forte |
| Quantité reçue ≤ quantité commandée | Service + contrainte de lecture | Nécessite l'agrégat de toutes les réceptions |
| Numéros uniques et sans trou | Table `number_sequences` + `unique` | Concurrence |
| Un seul admin actif restant | Service | Règle d'exploitation, pas de contrainte SQL simple |
| Statuts valides | `check` | Défense en profondeur |
