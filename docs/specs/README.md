# Spécifications — Application de gestion et de suivi des achats

> Thème du stage (L3 — ENI) : *« Conception et développement d'une application web de gestion et de suivi des achats et acquisitions de biens »*

Ce dossier est la **base de spécification** du projet. Elle est dérivée des 33 captures du cahier des charges fourni (`../specs/*.jpeg`), complétée et rendue implémentable pour la stack réellement présente dans le dépôt :

| Couche | Choix retenu | État du dépôt |
| --- | --- | --- |
| Frontend | **Next.js 16** (App Router, React 19, TypeScript, Tailwind v4, shadcn + Base UI, TanStack Query v5) | `frontend/` initialisé |
| Backend | **Spring Boot 4.1 / Java 17** (Web MVC, Security, Data JPA + JDBC, WebSocket, RestClient) | `backend/` initialisé |
| Base de données | **PostgreSQL** (Docker Compose fourni) | `backend/compose.yaml` |
| Migrations | Flyway | à ajouter |
| API | REST JSON versionnée `/api/v1`, OpenAPI 3 | à ajouter |
| Fichiers | Stockage local (dev) / S3-compatible (prod) | à ajouter |

## Plan de lecture

| # | Document | Contenu |
| --- | --- | --- |
| 00 | [Brief source](00-brief-source.md) | Reconstitution fidèle du cahier des charges + correspondance avec chaque capture |
| 01 | [Contexte, périmètre, exigences non fonctionnelles](01-contexte-perimetre.md) | Objectifs, acteurs, périmètre v1/v2, NFR, écarts assumés vs brief |
| 02 | [Exigences fonctionnelles](02-exigences-fonctionnelles.md) | Catalogue FR-xx avec règles métier et critères d'acceptation |
| 03 | [Rôles, droits et workflows](03-roles-workflows.md) | Matrice RBAC, machines à états, règles de transition |
| 04 | [Modèle de données](04-modele-de-donnees.md) | Schéma relationnel, énumérations, DDL PostgreSQL, index, jeu de données |
| 05 | [API REST](05-api-rest.md) | Endpoints, conventions, DTO, erreurs, pagination, sécurité |
| 06 | [Frontend Next.js](06-frontend-nextjs.md) | Arborescence, routes, composants, état serveur, auth, formulaires |
| 07 | [Backend Spring Boot](07-backend-springboot.md) | Packages, couches, transactions, sécurité, numérotation, audit, stockage |
| 08 | [Plan de tâches ordonné](08-plan-de-taches.md) | Backlog séquencé (dépendances, charges, sprints, jalons) |
| 09 | [Critères d'acceptation](09-criteres-acceptation.md) | Scénarios Gherkin des parcours critiques |
| 10 | [Décisions ouvertes et hypothèses](10-decisions-ouvertes.md) | Points à confirmer, zones coupées dans les captures, arbitrages |

## Conventions du projet

- **Langue** : code, API, noms de tables et de variables en **anglais** ; interface, documents et messages utilisateur en **français**.
- **Monnaie** : Ariary (MGA), stockée en `numeric(15,2)`, jamais en `double`.
- **Fuseau** : `Indian/Antananarivo` pour l'affichage, `timestamptz` en base.
- **Identifiants** : UUID v4 en base et dans l'API (pas d'IDs incrémentaux exposés) ; les *numéros métier* (`DA-2026-00125`, `BC-2026-0012`, `BR-2026-0007`) sont des champs texte uniques générés par un service dédié.
- **Erreurs** : RFC 9457 (`application/problem+json`) + `code` métier stable + `fieldErrors`.
- **Traçabilité** : toute transition d'état écrit une ligne dans `historique` (append-only).

## Règles d'or (à ne pas perdre en route)

1. **Aucun droit côté client** : chaque contrôle d'accès est appliqué côté Spring (méthode + requête), le front ne fait que masquer.
2. **Aucun montant calculé par le client** : totaux de commande, quantités restantes et budgets sont recalculés serveur.
3. **Aucune transition d'état implicite** : les statuts changent uniquement via une action explicite de l'API, journalisée.
4. **Traçabilité complète** : on doit pouvoir répondre aux 9 questions du §22 du brief (qui, quoi, pour quel service/agence, quel fournisseur, quel montant, livrée ?, quelle quantité reçue ?, affectée à qui ?, historique ?).

## État

- [x] Lecture et reconstitution du cahier des charges
- [x] Spécification fonctionnelle et modèle de données
- [x] Contrat d'API et architecture des deux applications
- [x] Backlog ordonné et jalons
- [ ] Validation des hypothèses par le porteur du projet (voir doc 10)
- [ ] Implémentation (démarrer par les tâches `T0.x` du doc 08)
