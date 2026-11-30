-- ============================================================================
-- V1 — Référentiel organisationnel et catalogue
-- Tables : agencies, services, roles, categories, items, suppliers,
--          supplier_categories
-- Données de référence : rôles, agences, services, catégories, 27 articles
--                        (cahier des charges §4)
-- ============================================================================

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
    identification_no   varchar(40),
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

-- ---------------------------------------------------------------------------
-- Données de référence
-- ---------------------------------------------------------------------------

insert into roles (code, label, description) values
    ('ADMINISTRATEUR', 'Administrateur', 'Paramétrage, utilisateurs, accès complet'),
    ('DEMANDEUR',      'Demandeur',      'Crée et suit ses demandes'),
    ('RESPONSABLE',    'Responsable',    'Valide ou rejette les demandes de son agence'),
    ('GESTIONNAIRE',   'Gestionnaire achats', 'Devis, commandes, réceptions, affectations'),
    ('AUDITEUR',       'Auditeur',       'Lecture seule des données et rapports');

insert into agencies (code, name, city) values
    ('TOL', 'Agence de Tôlagnaro', 'Tôlagnaro'),
    ('TNR', 'Siège Antananarivo', 'Antananarivo');

insert into services (code, name, agency_id)
select v.code, v.name, a.id
from (values
    ('INFO', 'Informatique', 'TOL'),
    ('FIN',  'Finance',      'TOL'),
    ('ACH',  'Achats',       'TOL'),
    ('LOG',  'Logistique',   'TNR')
) as v(code, name, agency_code)
join agencies a on a.code = v.agency_code;

insert into categories (code, label, position) values
    ('INFO',  'Matériel informatique',      1),
    ('MOB',   'Mobilier',                   2),
    ('FOUR',  'Fournitures et consommables', 3),
    ('AUTRE', 'Autres équipements',         4);

-- Cahier des charges §4, article par article
insert into items (category_id, code, label, unit)
select c.id, v.code, v.label, v.unit
from (values
    ('INFO',  'INFO-ORD', 'Ordinateur de bureau',          'UNITE'),
    ('INFO',  'INFO-LAP', 'Ordinateur portable',           'UNITE'),
    ('INFO',  'INFO-ECR', 'Écran',                         'UNITE'),
    ('INFO',  'INFO-IMP', 'Imprimante',                    'UNITE'),
    ('INFO',  'INFO-SCA', 'Scanner',                       'UNITE'),
    ('INFO',  'INFO-SRV', 'Serveur',                       'UNITE'),
    ('INFO',  'INFO-DIS', 'Disque SSD/HDD',                'UNITE'),
    ('INFO',  'INFO-OND', 'Onduleur',                      'UNITE'),
    ('INFO',  'INFO-SWT', 'Switch',                        'UNITE'),
    ('INFO',  'INFO-RTR', 'Routeur',                       'UNITE'),
    ('INFO',  'INFO-ACC', 'Accessoires informatiques',     'UNITE'),
    ('MOB',   'MOB-BUR',  'Bureau',                        'UNITE'),
    ('MOB',   'MOB-CHA',  'Chaise',                        'UNITE'),
    ('MOB',   'MOB-FAU',  'Fauteuil',                      'UNITE'),
    ('MOB',   'MOB-ARM',  'Armoire',                       'UNITE'),
    ('MOB',   'MOB-TAB',  'Table de réunion',              'UNITE'),
    ('MOB',   'MOB-ETA',  'Étagère',                       'UNITE'),
    ('MOB',   'MOB-RAN',  'Meuble de rangement',           'UNITE'),
    ('FOUR',  'FOUR-PAP', 'Papier',                        'CARTON'),
    ('FOUR',  'FOUR-CAR', 'Cartouches',                    'UNITE'),
    ('FOUR',  'FOUR-TON', 'Toners',                        'UNITE'),
    ('FOUR',  'FOUR-BUR', 'Fournitures de bureau',         'LOT'),
    ('FOUR',  'FOUR-CAB', 'Câbles',                        'UNITE'),
    ('FOUR',  'FOUR-ACC', 'Accessoires divers',            'LOT'),
    ('AUTRE', 'AUT-ELEC', 'Équipements électriques',       'UNITE'),
    ('AUTRE', 'AUT-SEC',  'Équipements de sécurité',       'UNITE'),
    ('AUTRE', 'AUT-TEC',  'Équipements techniques',        'UNITE')
) as v(cat, code, label, unit)
join categories c on c.code = v.cat;

insert into suppliers (company_name, address, phone, email, contact_name, identification_no)
values
    ('Société A', 'Rue du Commerce, Tôlagnaro', '+261 34 00 000 01', 'contact@societe-a.mg', 'M. Rabe', 'NIF 1234567890'),
    ('Société B', 'Zone industrielle, Tôlagnaro', '+261 34 00 000 02', 'contact@societe-b.mg', 'Mme Rasoa', 'NIF 0987654321'),
    ('Société C', 'Avenue de l''Indépendance, Antananarivo', '+261 34 00 000 03', 'contact@societe-c.mg', 'M. Andry', 'NIF 1122334455');

insert into supplier_categories (supplier_id, category_id)
select s.id, c.id
from suppliers s
join categories c on c.code in ('INFO', 'FOUR')
where s.company_name in ('Société A', 'Société B');
