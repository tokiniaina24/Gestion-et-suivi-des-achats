# Gestion et suivi des achats

Application web de gestion et de suivi des achats et acquisitions de biens : de l'expression du besoin
jusqu'à la réception et l'affectation, avec traçabilité complète.

Projet de stage L3 (ENI) — cahier des charges dans `specs/`, spécifications dans `docs/specs/`.

## Stack

| Couche | Technologie | Dossier |
| --- | --- | --- |
| Frontend | Next.js 16 (App Router), React 19, TypeScript, Tailwind v4, shadcn/Base UI, TanStack Query + Table | `frontend/` |
| Backend | Spring Boot 4.1, Java 17, Web MVC, Security, Data JPA + JDBC, Flyway | `backend/` |
| Base | PostgreSQL 16 | `backend/compose.yaml` |
| API | REST JSON `/api/v1`, OpenAPI (springdoc) | `docs/specs/05-api-rest.md` |

## Démarrage

### 1. Base de données

```bash
cd backend
docker compose up -d          # ou : podman compose up -d
```

Crée la base `projet_gest` (utilisateur `projet`, mot de passe `secret`, port 5432).
Les migrations Flyway s'appliquent automatiquement au démarrage du backend.

### 2. Backend

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

- API : http://localhost:8080/api/v1
- Diagnostic : http://localhost:8080/api/v1/system/info
- Swagger UI (profil `dev`) : http://localhost:8080/swagger-ui.html
- OpenAPI : http://localhost:8080/v3/api-docs

### 3. Frontend

```bash
cd frontend
npm install
npm run dev
```

- Application : http://localhost:3000

## Configuration

Copier `.env.example` en `.env` et adapter si besoin. Variables principales :

| Variable | Défaut | Rôle |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/projet_gest` | Connexion PostgreSQL |
| `DB_USER` / `DB_PASSWORD` | `projet` / `secret` | Identifiants de la base |
| `JWT_SECRET` | valeur de dev | Secret HS256 (≥ 32 octets, obligatoire en production) |
| `CORS_ORIGINS` | `http://localhost:3000` | Origines autorisées |
| `NEXT_PUBLIC_API_URL` | `http://localhost:8080/api/v1` | Base de l'API côté front |

## Comptes de démonstration (profil `dev`)

Créés automatiquement au premier démarrage si la base ne contient aucun compte :

| Compte | Mot de passe | Rôle |
| --- | --- | --- |
| `admin@example.mg` | `Admin@2026` | Administrateur (créé dans tous les profils) |
| `demandeur@example.mg` | `Demo@2026x` | Demandeur |
| `responsable@example.mg` | `Demo@2026x` | Responsable |
| `gestionnaire@example.mg` | `Demo@2026x` | Gestionnaire achats |

Le mot de passe administrateur se change par `APP_BOOTSTRAP_ADMIN_PASSWORD` ; il doit être modifié à la première connexion.

## Vérifications

```bash
cd backend  && ./mvnw verify      # 24 tests : domaine, sécurité, documents, recherche, paramétrage
cd frontend && npm run lint && npm run build
cd frontend && npm run e2e        # parcours complet Playwright (serveurs démarrés)
```

Guide de lancement, options, artefacts et dépannage : `docs/tests-e2e.md`.
Recette complète, mesures de performance et dette assumée : `docs/specs/13-recette.md`.
Scénario de démonstration chronométré : `docs/demo/soutenance.md`.

## Avancement

| Sprint | Contenu | État |
| --- | --- | --- |
| S0 | Socle : base, migrations, erreurs, OpenAPI, shell front, DataTable | ✅ livré |
| S1 | Identité : JWT, refresh en cookie, rôles, comptes, écran de connexion, garde de routes | ✅ livré |
| S2 | Référentiels : catégories, articles, fournisseurs, agences/services + administration des comptes | ✅ livré |
| S3 | Demandes : brouillon, lignes, numérotation, soumission, liste filtrable, détail | ✅ livré |
| S4 | Validation : file d'attente, approbation/rejet, timeline, formulaire de demande | ✅ livré |
| S5 | Devis : saisie, comparaison, sélection, commande préparée | ✅ livré |
| S6 | Commandes : envoi, confirmation, annulation, clôture, liste et fiche, PDF | ✅ livré |
| S7 | Réceptions : partielle/totale, contrôle du restant, avancement, PV PDF | ✅ livré |
| S8 | Parc : inventaire, affectation/révocation/réaffectation, fiche et cycle de vie | ✅ livré |
| S9 | Documents : pièces jointes, stockage local, droits hérités ; tableau de bord KPI/graphiques | ✅ livré |
| S10 | Recherche globale/avancée, notifications in-app, export CSV, journal d'audit | ✅ livré |
| S11 | Recette : 24 tests backend, E2E Playwright, performance 50 000 demandes, en-têtes et limitation de connexion, paramétrage applicatif, documentation finale | ✅ livré |

## Structure

```
backend/
  src/main/java/mg/udx/projet_gest/
    common/      erreurs RFC 9457, pagination, traceId
    config/      sécurité, CORS, OpenAPI
    system/      diagnostic
  src/main/resources/
    application.yml, application-dev.yml
    db/migration/   V1__reference.sql, ...
frontend/
  app/(app)/       shell applicatif et écrans
  components/      ui (shadcn), layout, data-table, feedback
  lib/api/         client typé, types, clés TanStack Query
  lib/format.ts    montants MGA, dates
docs/specs/        spécifications (lire README.md)
specs/             captures du cahier des charges
```

## Conventions

- Code, API et base en **anglais** ; interface et documentation en **français**.
- Montants en `numeric(15,2)` (Ariary), jamais de calcul monétaire côté client.
- Toute transition d'état est journalisée dans `audit_log`.
- Erreurs : `application/problem+json` avec `code`, `traceId`, `fieldErrors`.
