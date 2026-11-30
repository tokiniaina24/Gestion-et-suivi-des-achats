# Gestion et suivi des achats

## Rapport de projet — stage L3 ENI

**Application web de gestion et de suivi des achats et acquisitions de biens**
De l'expression du besoin jusqu'à la réception et l'inventaire, avec traçabilité complète.

| Élément | Valeur |
| --- | --- |
| Projet | Gestion et suivi des achats |
| Cadre | Stage de licence 3 — ENI |
| Durée planifiée | 62,5 jours de développement, 11 sprints (S0 → S11) |
| Stack | Next.js 16 · Spring Boot 4.1 · PostgreSQL 16 |
| Livraison | Application fonctionnelle, 21 tests backend, 1 parcours E2E |

---

## 1. Contexte et objectifs

Dans une organisation qui achète du matériel informatique, du mobilier et des fournitures, la demande naît souvent d'un courriel, d'un tableur ou d'une fiche papier. Le besoin est validé oralement, le fournisseur est choisi sur un devis perdu, et le bien livré n'est rattaché à rien. Ce fonctionnement produit trois défauts : aucune source unique, aucune traçabilité, et un budget constaté après engagement.

L'objectif du projet est de remplacer cette chaîne informelle par un processus unique et outillé : une demande numérotée, une validation explicite, une comparaison de devis, une commande, une réception contrôlée, puis un bien inventorié et affecté. Chaque étape laisse une trace horodatée et nominative.

Le projet poursuit quatre objectifs techniques :

- **Un modèle de données contraint** : les règles métier (un seul devis retenu, quantité reçue bornée, numéros uniques) sont tenues par la base et le service, pas seulement par l'écran.
- **Une API stable** : REST JSON versionnée, erreurs normalisées, codes métier stables.
- **Une interface qui suit le processus** : chaque rôle voit ce qu'il doit traiter, avec le périmètre qui lui correspond.
- **Une exploitation simple** : trois processus (front, API, base), aucune dépendance externe obligatoire.

---

## 2. Périmètre fonctionnel

### 2.1 Cinq rôles

| Rôle | Responsabilité principale |
| --- | --- |
| Demandeur | Exprime le besoin, suit sa demande, consulte ses biens |
| Responsable | Valide ou rejette les demandes de son agence |
| Gestionnaire achats | Devis, commande, réception, inventaire et affectation |
| Administrateur | Comptes, organisation, paramétrage, journal |
| Auditeur | Lecture transverse, journal d'audit |

Le périmètre de lecture est appliqué côté serveur : un demandeur ne voit que ses demandes, un responsable celles de son agence, les rôles transverses voient l'ensemble. Les transitions sont également contrôlées par la séparation des tâches : un validateur ne peut pas traiter sa propre demande.

### 2.2 Le parcours en six étapes

1. **Demande** — brouillon modifiable, puis soumission qui génère un numéro `DA-AAAA-NNNNN`.
2. **Validation** — un ou deux niveaux selon le seuil (5 000 000 MGA), rejet motivé obligatoire.
3. **Devis** — un devis par fournisseur et par demande, comparaison automatique des prix, délais et conformité budgétaire.
4. **Commande** — la sélection d'un devis crée la commande `BC-AAAA-NNNN`, avec répartition au centime des montants sur les lignes.
5. **Réception** — partielle ou totale, avec refus de tout dépassement du restant et procès-verbal.
6. **Inventaire** — chaque unité reçue devient un bien `INFO-AAAA-NNN`, affecté à un agent et/ou un service, révocable et réaffectable.

### 2.3 Fonctions transverses

Recherche globale et avancée (9 critères), notifications in-app, pièces jointes, tableau de bord, exports CSV, journal d'audit.

---

## 3. Stack technique

| Couche | Technologie | Rôle dans le projet |
| --- | --- | --- |
| Frontend | Next.js 16 (App Router), React 19, TypeScript | Interface, routes protégées, rendu partiel |
| UI | Tailwind v4, primitives shadcn/Base UI écrites à la main | Cohérence visuelle sans dépendance lourde |
| État serveur | TanStack Query v5, TanStack Table v8 | Cache, invalidations, tableaux filtrables |
| Backend | Spring Boot 4.1, Java 17, Web MVC | API REST, sécurité, transactions |
| Persistance | Spring Data JPA + JdbcClient | Entités métier, agrégats SQL du tableau de bord |
| Migrations | Flyway (V1 → V9) | Schéma versionné, `ddl-auto: validate` |
| Base | PostgreSQL 16 | Contraintes, index partiels, trigram |
| Documents | OpenPDF | Bon de commande et procès-verbal de réception |
| Documentation | springdoc 3.2.0 | OpenAPI et Swagger UI en développement |

Deux choix méritent d'être signalés. Les primitives d'interface ont été écrites à la main plutôt que générées par la CLI shadcn, qui réécrivait le thème et cassait la cohérence visuelle. Les mappers sont manuels : l'écosystème MapStruct n'était pas encore aligné sur Spring Boot 4.1 au démarrage du projet.

---

## 4. Architecture

L'application suit une architecture en trois processus, sans broker ni cache externe.

- **Navigateur** : Next.js sert les pages et appelle l'API en `Bearer`.
- **API** : Spring Boot organise le domaine en modules (`purchasing`, `catalog`, `identity`, `document`, `dashboard`, `notification`, `audit`, `numbering`). Chaque module porte ses entités, ses services et ses contrôleurs.
- **PostgreSQL** : schéma migré par Flyway, contraintes `check`, index partiels (unicité du devis retenu, du numéro d'inventaire actif), index trigram pour la recherche.
- **Stockage** : abstraction `StoragePort`, implémentation locale en développement (clé UUID + extension, empreinte SHA-256).

Les agrégats du tableau de bord sont calculés en SQL (`count(*) filter`, `date_trunc`) avec un cache mémoire de 60 secondes, plutôt qu'en chargeant des entités.

---

## 5. Modèle de données

Onze tables métier, réparties en deux familles.

| Famille | Tables | Nature |
| --- | --- | --- |
| Référentiels | `agencies`, `services`, `roles`, `categories`, `items`, `suppliers`, `supplier_categories` | Stables, alimentés en V1 |
| Identité | `users`, `user_roles`, `refresh_tokens` | Comptes et sessions |
| Flux | `purchase_requests`, `purchase_request_lines`, `approvals`, `quotes`, `purchase_orders`, `purchase_order_lines`, `receptions`, `reception_lines`, `assignments` | Cycle de vie complet |
| Transverse | `documents`, `notifications`, `audit_log`, `number_sequences`, `workflow_rules` | Pièces, alertes, traçabilité, numérotation |

Règles structurantes :

- Montants en `numeric(15,2)`, quantités en `numeric(12,2)`, jamais de calcul monétaire côté client.
- Un seul devis retenu par demande : index unique partiel.
- Un seul bien actif par numéro d'inventaire : index unique partiel.
- `audit_log` est append-only, alimenté dans la transaction métier.
- Les numéros sont générés par `number_sequences` avec `upsert … returning` : un rollback n'immobilise aucun numéro.

---

## 6. API REST

L'API est versionnée sous `/api/v1`, paginée, et renvoie les erreurs en `application/problem+json` avec un code métier stable (`INVALID_STATE_TRANSITION`, `BUDGET_EXCEEDED`, `RECEPTION_EXCEDENTAIRE`, `SELF_VALIDATION`…).

| Domaine | Endpoints représentatifs |
| --- | --- |
| Identité | `POST /auth/login`, `POST /auth/refresh`, `GET /auth/me` |
| Demandes | `GET/POST /purchase-requests`, `POST /{id}/submit`, `GET /{id}/timeline` |
| Validation | `GET /approvals/pending`, `POST /approvals/{id}/approve|reject` |
| Devis | `GET/POST /purchase-requests/{id}/quotes`, `POST /quotes/{id}/retain` |
| Commandes | `GET /purchase-orders`, `POST /{id}/send|confirm|cancel|close`, `GET /{id}/document` |
| Réceptions | `POST /purchase-orders/{id}/receptions`, `GET /{id}/receipt-progress`, `GET /receptions/{id}/document` |
| Parc | `GET/POST /assignments`, `POST /{id}/revoke|reassign`, `GET /assignable-lines` |
| Pilotage | `GET /dashboard/summary`, `/purchases-by-month`, `/purchases-by-supplier` |
| Transverse | `/documents`, `/notifications`, `/search`, `/exports/{kind}.csv`, `/audit-log` |

---

## 7. Sécurité

- **Authentification** : JWT d'accès de 15 minutes, refresh token en cookie `HttpOnly` + `SameSite=Lax`, rotation à chaque renouvellement.
- **Autorisation** : `@PreAuthorize` par rôle, doublé d'un périmètre de lecture dans les specifications (agence, demandeur).
- **En-têtes** : CSP `default-src 'none'`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, HSTS, `Permissions-Policy`, `Cross-Origin-Resource-Policy`.
- **Brute force** : dix échecs par IP et par minute, puis `429 TOO_MANY_REQUESTS` ; une connexion réussie remet le compteur à zéro.
- **Fichiers** : liste blanche MIME, plafond 10 Mo, clé UUID, empreinte SHA-256, suppression réservée à l'auteur ou à l'administrateur.
- **Erreurs** : jamais de stacktrace exposée, `traceId` pour la corrélation des logs.

---

## 8. Qualité

### 8.1 Tests

| Niveau | Volume | Exemple |
| --- | --- | --- |
| Tests d'intégration backend | 21 | parcours complet demande → affectation (`WorkflowApiTest`) |
| Sécurité | 3 | en-têtes, 401/403/404, limitation des tentatives |
| E2E navigateur | 1 scénario | Playwright, ~12 s, du formulaire de demande à la recherche globale |

### 8.2 Performance

Jeu de charge : 50 000 demandes sur 12 mois, 20 appels par scénario.

| Scénario | p50 | p95 |
| --- | --- | --- |
| Liste paginée | 69 ms | 91 ms |
| Liste filtrée | 34 ms | 42 ms |
| Recherche par numéro | 28 ms | 34 ms |
| Recherche globale | 11 ms | 14 ms |
| Tableau de bord | 6 ms | 7 ms |
| Recherche texte très fréquente | 146 ms | 161 ms |

L'objectif de p95 sous 400 ms est tenu sur tous les scénarios. Les index trigram ajoutés en V9 ont divisé par quatre le temps de recherche par numéro.

---

## 9. Exploitation

```bash
podman start projet-gest-db
cd backend  && java -jar target/projet_gest-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
cd frontend && npm run start
```

- API : `http://localhost:8080/api/v1`
- Front : `http://localhost:3000`
- Diagnostic : `GET /api/v1/system/info`
- Migrations : appliquées au démarrage, version attendue `V9`

Les secrets (JWT, base, comptes) passent par des variables d'environnement ; `.env` n'est jamais versionné.

---

## 10. Limites et perspectives

Le périmètre livré couvre l'intégralité du parcours P0. Quatre fonctions restent explicitement hors périmètre, documentées au plus près des endpoints concernés :

- annulation d'une réception et retour de bien avec constat d'état (priorité P2) ;
- export XLSX et rapport mensuel imprimable (CSV livré) ;
- page de paramétrage des seuils et préfixes (les valeurs sont en base ou en constantes) ;
- notifications e-mail et temps réel (repli par polling 60 s).

Les perspectives naturelles sont l'authentification via l'annuaire de l'établissement, la signature électronique des bons de commande, et un module de maintenance du parc (garanties, interventions).

---

## 11. Conclusion

Le projet livre une application cohérente avec son cahier des charges : un processus unique, des garde-fous vérifiables, une interface qui suit les rôles, et une qualité mesurée plutôt qu'affirmée. Les décisions techniques — contraintes en base, transactions explicites, pas de dépendance inutile — ont été prises pour que l'outil reste compréhensible et maintenable par un développeur seul, ce qui était la contrainte réelle du stage.
