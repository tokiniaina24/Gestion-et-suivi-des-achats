# Gestion et suivi des achats

Application web de gestion et de suivi des achats et acquisitions de biens : de l'expression du besoin
jusqu'à la réception et l'affectation, avec traçabilité complète.

Projet de stage L3 (ENI) — cahier des charges dans `specs/`, spécifications dans `docs/specs/`.

## 🚀 Démarrage rapide en local

**0. Lancer Docker Desktop** et attendre qu'il soit prêt (`docker info` doit répondre sans erreur).

Puis ouvrir **trois terminaux**, chacun placé à la racine du projet, et taper les commandes **une ligne à la fois**.

> Sous Windows PowerShell, n'enchaînez pas les commandes avec `&&` : PowerShell 5.1 (celui de Windows)
> ne le reconnaît pas et affiche « Le jeton « && » n'est pas un séparateur d'instruction valide ».

**Windows (PowerShell)**

```powershell
# Terminal 1 — base PostgreSQL (Docker, port 5433)
cd backend
docker compose up -d

# Terminal 2 — API Spring Boot (port 8080)
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"

# Terminal 3 — interface Next.js (port 3000)
cd frontend
npm install
npm run build
npm start
```

**Linux / macOS / Git Bash**

```bash
# Terminal 1
cd backend
docker compose up -d

# Terminal 2
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Terminal 3
cd frontend
npm install
npm run build
npm start
```

- Le backend est prêt quand il affiche `Started ProjetGestApplication`. Les migrations Flyway
  (10 au premier lancement) s'appliquent automatiquement.
- Lancer le frontend **une fois le backend démarré**, puis ouvrir **http://localhost:3000**.
- Se connecter avec `demandeur@example.mg` / `Demo@2026x`
  (autres comptes : voir *Comptes de démonstration*).
- `npm install` et `npm run build` ne sont nécessaires qu'au premier lancement ou après une modification du
  code frontend. Sinon, `npm start` suffit. Pour développer avec rechargement à chaud, utiliser `npm run dev`
  à la place de `npm run build` puis `npm start`.

Détails, prérequis et dépannage dans les sections ci-dessous.

## Stack

| Couche | Technologie | Dossier |
| --- | --- | --- |
| Frontend | Next.js 16 (App Router), React 19, TypeScript, Tailwind v4, shadcn/Base UI, TanStack Query + Table | `frontend/` |
| Backend | Spring Boot 4.1, Java 17, Web MVC, Security, Data JPA + JDBC, Flyway | `backend/` |
| Base | PostgreSQL 16 | `backend/compose.yaml` |
| API | REST JSON `/api/v1`, OpenAPI (springdoc) | `docs/specs/05-api-rest.md` |

## Prérequis

| Outil | Version | Vérifier avec |
| --- | --- | --- |
| Java (JDK) | 17 ou plus (testé avec Temurin 21) | `java -version` |
| Node.js / npm | Node 20 ou plus | `node -v` |
| Docker Desktop (ou Podman) | démarré avant l'étape 1 | `docker info` |

Maven n'est pas nécessaire : le wrapper `mvnw` / `mvnw.cmd` le télécharge.

## Démarrage

Ouvrir **trois terminaux** à la racine du projet. Ils restent ouverts pendant toute la session.

### 1. Base de données (PostgreSQL dans Docker)

```bash
cd backend
docker compose up -d          # ou : podman compose up -d
```

Crée la base `projet_gest` (utilisateur `projet`, mot de passe `secret`), exposée sur le port **5433** de la machine.
On évite volontairement 5432 pour ne pas entrer en conflit avec un PostgreSQL installé localement.
Pour choisir un autre port : `DB_PORT=5434 docker compose up -d` (et adapter `DB_URL`, voir *Configuration*).
Les migrations Flyway s'appliquent automatiquement au démarrage du backend.

Arrêter la base : `docker compose stop`. Repartir d'une base vide : `docker compose down -v`.

### 2. Backend (Spring Boot, port 8080)

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Sous Windows (PowerShell / cmd) :

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Le backend est prêt quand le terminal affiche `Started ProjetGestApplication`. Au premier lancement,
le téléchargement des dépendances Maven prend quelques minutes.

- API : http://localhost:8080/api/v1
- Diagnostic (authentification requise) : http://localhost:8080/api/v1/system/info
- Swagger UI (profil `dev`) : http://localhost:8080/swagger-ui.html
- OpenAPI : http://localhost:8080/v3/api-docs

### 3. Frontend (Next.js, port 3000)

```bash
cd frontend
npm install        # première fois uniquement
npm run build      # première fois, puis après chaque modification du frontend
npm start
```

Pour développer avec rechargement à chaud : `npm run dev` (à la place de `build` + `start`).
`NEXT_PUBLIC_API_URL` est figé au moment du `npm run build` : relancer le build si vous changez cette variable.

- Application : http://localhost:3000 (se connecter avec un des *comptes de démonstration* ci-dessous)

## Configuration

Les valeurs par défaut suffisent pour le développement local : aucun fichier `.env` n'est nécessaire.

> **Attention :** ni Spring Boot ni Next.js ne lisent automatiquement le `.env` de la racine.
> `.env.example` liste les variables disponibles. Pour les surcharger :
> - **backend** : définir les variables dans le terminal avant `mvnw`
>   (bash : `export DB_URL=...` ; PowerShell : `$env:DB_URL="..."`) ;
> - **frontend** : créer `frontend/.env.local` (par exemple `NEXT_PUBLIC_API_URL=...`), puis relancer `npm run dev`.

| Variable | Défaut | Rôle |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5433/projet_gest` | Connexion PostgreSQL |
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

## Dépannage

| Symptôme | Cause / solution |
| --- | --- |
| PowerShell : `npm : Impossible de charger le fichier ...\npm.ps1, car l'exécution de scripts est désactivée` | Politique d'exécution Windows trop stricte. Une fois pour toutes : `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` (répondre `O`), puis rouvrir le terminal. Sans rien modifier : taper `npm.cmd` à la place de `npm` (ex. `npm.cmd install`). |
| PowerShell : `Le jeton « && » n'est pas un séparateur d'instruction valide` | PowerShell 5.1 ne connaît pas `&&` : taper les commandes une par une. |
| `failed to connect to the docker API ... dockerDesktopLinuxEngine` | Docker Desktop n'est pas lancé : le démarrer, attendre que `docker info` réponde, relancer l'étape 1. |
| `Bind for 0.0.0.0:5433 failed: port is already allocated` | Le port est déjà pris : utiliser `DB_PORT=<autre port>` et adapter `DB_URL`. |
| Backend : `Connection refused` / `password authentication failed` | La base Docker n'est pas démarrée, ou le backend vise un autre PostgreSQL (vérifier le port dans `DB_URL`). |
| Backend : `Port 8080 was already in use` | Un autre backend tourne déjà : l'arrêter, ou lancer avec `SERVER_PORT=8081` (et adapter `NEXT_PUBLIC_API_URL` et `CORS_ORIGINS`). |
| Frontend : erreur réseau ou CORS à la connexion | Le backend n'est pas démarré, ou `CORS_ORIGINS` ne contient pas l'URL du front. |
| `/api/v1/system/info` renvoie 401 | Comportement normal : la route exige un jeton (se connecter d'abord). |

## Vérifications

Depuis `backend/` :

```bash
./mvnw verify          # Windows : .\mvnw.cmd verify — 24 tests : domaine, sécurité, documents, recherche, paramétrage
```

Depuis `frontend/` :

```bash
npm run lint
npm run build
npm run e2e            # parcours complet Playwright (serveurs démarrés)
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
