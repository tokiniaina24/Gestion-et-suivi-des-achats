# 13 — Recette et qualité (S11)

Ce document clôt le projet : ce qui est testé, comment, avec quels résultats mesurés, et ce qui reste explicitement hors périmètre.

## 13.1 Architecture de démonstration

```mermaid
flowchart LR
    U[Navigateur] -->|HTTPS / JSON| N[Next.js 16<br/>App Router]
    N -->|/api/v1 Bearer| S[Spring Boot 4.1<br/>Web MVC + Security]
    S -->|JPA / JdbcClient| P[(PostgreSQL 16)]
    S -->|StoragePort| F[(Stockage local<br/>./storage)]
    S -->|PDF| O[OpenPDF]
```

Trois processus : front (3000), API (8080), base (5433). Aucun cache externe, aucun broker : la démonstration tient sur un poste.

## 13.2 Cycle de vie d'une demande

```mermaid
stateDiagram-v2
    [*] --> BROUILLON
    BROUILLON --> EN_ATTENTE_VALIDATION: soumission (numéro DA)
    EN_ATTENTE_VALIDATION --> VALIDEE: dernier niveau approuvé
    EN_ATTENTE_VALIDATION --> REJETEE: rejet motivé
    VALIDEE --> CONSULTATION_FOURNISSEURS: premier devis
    VALIDEE --> DEVIS_RECUS: devis saisi
    DEVIS_RECUS --> FOURNISSEUR_RETENU: devis retenu
    FOURNISSEUR_RETENU --> COMMANDE_PASSEE: commande BC créée
    COMMANDE_PASSEE --> RECEPTIONNEE: réception complète
    RECEPTIONNEE --> AFFECTEE: biens inventoriés
    AFFECTEE --> CLOTUREE
    BROUILLON --> ANNULEE
    EN_ATTENTE_VALIDATION --> ANNULEE
```

Transitions refusées en `409 INVALID_STATE_TRANSITION` ; dépassement de budget en `422 BUDGET_EXCEEDED` ; quantité reçue excédentaire en `422 RECEPTION_EXCEDENTAIRE`.

## 13.3 Tests automatisés

### Backend — 24 tests, `./mvnw test`

| Classe | Cas | Ce qui est couvert |
| --- | --- | --- |
| `AuthApiTest` | 4 | login, refresh, rôles, changement de mot de passe |
| `CatalogApiTest` | 3 | articles, catégories, fournisseurs |
| `RequestApiTest` | 4 | brouillon, soumission numérotée, filtres, périmètre |
| `WorkflowApiTest` | 2 | parcours complet demande → validation → devis → commande → réception → affectation ; auto-validation refusée |
| `DocumentDashboardApiTest` | 2 | upload/liste/suppression, MIME refusé, agrégats |
| `Sprint10ApiTest` | 2 | notification à la soumission, recherche, export CSV, journal réservé |
| `SecurityHardeningTest` | 3 | en-têtes, 401/403/404, limitation des tentatives (429) |
| `SettingsApiTest` | 3 | accès ADMIN seul, valeur invalide refusée, seuil qui change réellement le nombre de validations |
| `ProjetGestApplicationTests` | 1 | chargement du contexte |

`WorkflowApiTest` est le test pivot : il traverse les six sprints fonctionnels sur une base réelle, avec les mêmes garde-fous que l'interface.

### Front — 1 scénario Playwright, `npm run e2e`

`e2e/parcours-complet.spec.ts` rejoue le parcours dans un vrai navigateur : création et soumission par le demandeur, approbation par le responsable, devis et sélection par le gestionnaire, envoi/confirmation/réception, affectation du bien, puis recherche globale. Durée mesurée : **~12 s** avec les serveurs démarrés.

Prérequis : `npm run start` (front), backend et PostgreSQL actifs ; Chromium système (`/usr/sbin/chromium-browser`, surchargeable par `CHROMIUM_PATH`). Guide détaillé : `docs/tests-e2e.md`.

## 13.4 Performance mesurée (T10.2)

Jeu de charge : **50 000 demandes** générées par `backend/src/main/resources/db/load/perf-seed.sql`, réparties sur 12 mois, statuts et priorités variés ; `ANALYZE` puis 20 appels par scénario, p50/p95 côté client.

| Scénario | p50 | p95 | Verdict |
| --- | --- | --- | --- |
| Liste paginée (20) | 69 ms | 91 ms | ✅ |
| Liste filtrée par statut | 34 ms | 42 ms | ✅ |
| Recherche texte « charge » (50 000 lignes correspondantes) | 146 ms | 161 ms | ✅ |
| Recherche par numéro `PERF-042` | 28 ms | 34 ms | ✅ |
| Recherche globale | 11 ms | 14 ms | ✅ |
| Tableau de bord 12 mois | 6 ms | 7 ms | ✅ |
| Achats par mois | 10 ms | 16 ms | ✅ |

Objectif NFR : p95 < 400 ms — tenu sur tous les scénarios, sans cache applicatif autre que les 60 s du tableau de bord.

**Effet des index trigram (V9)** : recherche par numéro 130 → 28 ms, recherche globale 54 → 11 ms. La recherche textuelle sur un terme présent dans toutes les lignes reste bornée par le nombre de correspondances (pas par l'index) — c'est attendu, et c'est pourquoi le p95 reste sous 400 ms sans pagination agressive.

Après mesure, les 50 000 lignes sont supprimées et `VACUUM ANALYZE` exécuté : la base de démonstration reste légère (4 demandes, 1 commande, 4 biens).

## 13.5 Sécurité (T10.3)

| Contrôle | Mise en œuvre | Vérifié par |
| --- | --- | --- |
| Authentification | JWT courte durée (15 min), refresh en cookie `HttpOnly` + `SameSite=Lax` | `AuthApiTest` |
| Autorisation | `@PreAuthorize` par rôle + périmètre dans les specifications | `SecurityHardeningTest` |
| En-têtes | `X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy`, CSP `default-src 'none'`, HSTS, COOP/CORP, Permissions-Policy | `SecurityHardeningTest` |
| Brute force | 10 échecs/minute par IP, remise à zéro sur succès | `SecurityHardeningTest` |
| Uploads | Liste blanche MIME, taille paramétrable (10 Mo par défaut), clé UUID, SHA-256, suppression auteur/admin | `DocumentDashboardApiTest` |
| Secrets | Variables d'environnement, `.env` ignoré, aucune valeur en dur dans le code | `git ls-files` (revue) |
| Erreurs | `application/problem+json`, code métier stable, jamais de stacktrace | transverse |

## 13.6 Dette assumée

| Élément | Statut | Impact démonstration |
| --- | --- | --- |
| `POST /receptions/{id}/cancel` (FR-P7, P2) | non implémenté | aucun scénario ne l'utilise |
| `POST /assignments/{id}/return` (retour avec état) | non implémenté ; `revoke` couvre le retour simple | aucun |
| Export XLSX et rapport mensuel PDF (FR-B4/B6) | CSV uniquement | aucun |
| Notifications e-mail / WebSocket (FR-N3/N4) | non implémentés ; repli polling 60 s | aucun |
| `PUT /purchase-orders/{id}` (édition des lignes préparées) | non implémenté | annulation + nouvelle sélection |

Ces écarts sont également consignés dans `05-api-rest.md`, au plus près des endpoints concernés.
