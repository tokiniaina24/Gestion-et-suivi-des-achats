# 05 — API REST

## 5.1 Conventions

| Sujet | Règle |
| --- | --- |
| Base URL | `/api/v1` (le préfixe est dans `server.servlet.context-path` ou dans le mapping) |
| Format | JSON UTF-8 ; upload en `multipart/form-data` ; téléchargement en flux binaire |
| Nommage | `camelCase` pour les champs JSON, `snake_case` en base |
| Dates | `yyyy-MM-dd` ; horodatages ISO-8601 avec fuseau (`2026-10-01T09:15:00+03:00`) |
| Montants | Nombre JSON (`10500000.00`) en `BigDecimal` côté serveur ; **aucun calcul monétaire côté client** |
| Identifiants | UUID en chaîne |
| Pagination | `?page=0&size=20&sort=requestDate,desc` → `{ "content": [...], "page": 0, "size": 20, "totalElements": 42, "totalPages": 3 }` |
| Filtres | Paramètres de requête nommés, tous optionnels, combinables en ET |
| Recherche texte | `?q=` (insensible à la casse, `unaccent` non requis en v1) |
| Versionnage | Dans l'URL ; les ruptures donnent `/api/v2` |
| Authentification | `Authorization: Bearer <accessToken>` ; le refresh token voyage en cookie `HttpOnly` |
| Idempotence | `Idempotency-Key` (UUID client) accepté sur les POST de création de document numéroté ; rejouer la même clé renvoie la même ressource |
| Concurrence | Champ `version` dans les réponses des agrégats modifiables ; renvoyer `If-Match: <version>` (ou `version` dans le corps) → `409` si obsolète |

## 5.2 Format d'erreur (RFC 9457)

```json
{
  "type": "https://api.example.mg/errors/reception-excedentaire",
  "title": "Quantité reçue supérieure au restant",
  "status": 422,
  "detail": "La ligne « Chaise » attend 4 au maximum, 6 ont été saisies.",
  "code": "RECEPTION_EXCEDENTAIRE",
  "instance": "/api/v1/purchase-orders/3f2b.../receptions",
  "traceId": "b7c9f1e2",
  "fieldErrors": [
    { "field": "lines[0].quantityReceived", "message": "Maximum 4" }
  ]
}
```

### Codes métier stables

| Code | HTTP | Sens |
| --- | --- | --- |
| `VALIDATION_ERROR` | 400 | Corps invalide (Bean Validation) |
| `AUTHENTICATION_FAILED` | 401 | Identifiants invalides ou compte verrouillé |
| `TOKEN_EXPIRED` | 401 | Access token expiré (le client tente un refresh) |
| `ACCESS_DENIED` | 403 | Rôle ou périmètre insuffisant |
| `NOT_FOUND` | 404 | Ressource inexistante ou hors périmètre (on ne révèle pas l'existence) |
| `CONFLICT` | 409 | Version obsolète, doublon, état incompatible |
| `INVALID_STATE_TRANSITION` | 409 | Transition de statut interdite (ex. valider une demande rejetée) |
| `DUPLICATE_QUOTE` | 409 | Un devis existe déjà pour ce fournisseur et cette demande |
| `RECEPTION_EXCEDENTAIRE` | 422 | Quantité reçue > quantité restante |
| `BUDGET_EXCEEDED` | 422 | Devis au-delà du budget estimatif sans justification |
| `UNSUPPORTED_FILE_TYPE` | 415 | Extension/MIME non autorisé |
| `FILE_TOO_LARGE` | 413 | Fichier > limite paramétrée |
| `LAST_ADMIN` | 422 | Retrait du dernier administrateur actif |
| `SELF_VALIDATION` | 422 | Tentative de validation de sa propre demande |

`traceId` provient du `MDC` et se retrouve dans les logs — c'est le lien entre une capture d'écran d'erreur et le serveur.

## 5.3 Authentification

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| POST | `/auth/login` | public | `{email, password}` → `{accessToken, expiresIn, user}` + cookie `refresh_token` |
| POST | `/auth/refresh` | cookie | Renouvelle l'access token (rotation du refresh token) |
| POST | `/auth/logout` | public | Révoque le refresh token, efface le cookie (public : une session doit pouvoir être fermée même avec un access token expiré) |
| GET | `/auth/me` | authentifié | `{id, firstName, lastName, email, roles[], agency, service, mustChangePassword}` |
| POST | `/auth/change-password` | authentifié | `{currentPassword, newPassword}` |

```http
POST /api/v1/auth/login
Content-Type: application/json

{ "email": "toky@example.mg", "password": "••••••••••" }
```

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "expiresIn": 900,
  "user": {
    "id": "0b0f...",
    "firstName": "Toky",
    "lastName": "Rakoto",
    "email": "toky@example.mg",
    "roles": ["GESTIONNAIRE"],
    "agency": { "id": "…", "code": "TOL", "name": "Agence de Tôlagnaro" },
    "service": { "id": "…", "code": "ACH", "name": "Achats" },
    "mustChangePassword": false
  }
}
```

JWT : `sub` = id utilisateur, `email`, `roles`, `agencyId`, `serviceId`, `exp`, `iat`, `jti`. Aucune donnée sensible.

## 5.4 Utilisateurs et organisation

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| GET | `/users` | ADMIN | Filtres `q`, `role`, `agencyId`, `serviceId`, `active` |
| POST | `/users` | ADMIN | Crée l'utilisateur, renvoie `temporaryPassword` **une seule fois** |
| GET | `/users/{id}` | ADMIN, soi | Fiche utilisateur |
| PUT | `/users/{id}` | ADMIN | Met à jour les champs (hors mot de passe) |
| PUT | `/users/{id}/roles` | ADMIN | `{roleCodes: ["DEMANDEUR","RESPONSABLE"]}` |
| PATCH | `/users/{id}/status` | ADMIN | `{active: false}` |
| POST | `/users/{id}/password-reset` | ADMIN | Mot de passe temporaire + `mustChangePassword = true` |
| DELETE | `/users/{id}` | ADMIN | Désactivation logique (jamais de suppression physique) |
| GET/POST/PUT/DELETE | `/agencies`, `/agencies/{id}` | ADMIN (lecture : authentifié) | CRUD agences |
| GET/POST/PUT/DELETE | `/services`, `/services/{id}` | ADMIN (lecture : authentifié) | CRUD services |

Règles : `email` et `employee_number` uniques (insensible à la casse pour l'email) ; on ne peut pas se désactiver soi-même ; on ne peut pas retirer le rôle au dernier administrateur actif (`LAST_ADMIN`).

## 5.5 Référentiels catalogue

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| GET | `/categories` | authentifié | Liste complète (petite table, non paginée) |
| POST/PUT/DELETE | `/categories`, `/categories/{id}` | ADMIN | CRUD |
| GET | `/items` | authentifié | Filtres `q`, `categoryId`, `active` ; paginé |
| POST/PUT/DELETE | `/items`, `/items/{id}` | ADMIN | CRUD ; suppression impossible si utilisé → désactivation |
| GET | `/suppliers` | authentifié | Filtres `q`, `categoryId`, `active` |
| GET/POST/PUT/DELETE | `/suppliers`, `/suppliers/{id}` | ADMIN, GESTIONNAIRE | CRUD |
| GET | `/suppliers/{id}/purchases` | ADMIN, GESTIONNAIRE, AUDITEUR | Historique d'achats : total, 10 dernières commandes (livré avec les commandes, S6) |

> Les `DELETE` des référentiels sont des **suppressions logiques** (`deleted_at`, `active = false`) : aucune donnée référencée par une demande ou une commande ne disparaît. Une catégorie contenant encore des articles est refusée en `409 CONFLICT` ; pour la retirer, on la désactive.

```json
// GET /suppliers/{id}
{
  "id": "5c1e…",
  "companyName": "Société A",
  "address": "Rue du Commerce, Tôlagnaro",
  "phone": "+261 34 00 000 00",
  "email": "contact@societe-a.mg",
  "contactName": "M. Rabe",
  "identificationNo": "NIF 1234567890",
  "categories": [{ "id": "…", "code": "INFO", "label": "Matériel informatique" }],
  "active": true,
  "purchaseStats": { "ordersCount": 12, "totalAmount": 84500000.00, "lastOrderDate": "2026-09-30" }
}
```

## 5.6 Demandes d'achat

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| GET | `/purchase-requests` | authentifié (périmètre) | Filtres : `q`, `status`, `requesterId`, `agencyId`, `serviceId`, `categoryId`, `from`, `to`, `minAmount`, `maxAmount`, `priority` |
| POST | `/purchase-requests` | DEMANDEUR, GESTIONNAIRE, ADMIN | Crée un **brouillon** (pas de numéro) |
| GET | `/purchase-requests/{id}` | périmètre | Détail complet (lignes, devis, commande, réceptions, documents) |
| PUT | `/purchase-requests/{id}` | auteur, ADMIN | Modifie tant que `BROUILLON` (ou `EN_ATTENTE_VALIDATION` pour un ADMIN, journalisé) |
| DELETE | `/purchase-requests/{id}` | auteur, ADMIN | Supprime un brouillon |
| POST | `/purchase-requests/{id}/submit` | auteur, ADMIN | Attribue le numéro, passe en `SOUMISE` → `EN_ATTENTE_VALIDATION` |
| POST | `/purchase-requests/{id}/cancel` | auteur, ADMIN | `ANNULEE` avant validation |
| POST | `/purchase-requests/{id}/duplicate` | auteur | Nouveau brouillon copié (P2) |
| GET | `/purchase-requests/{id}/timeline` | périmètre | Événements agrégés (demande + devis + commande + réceptions + affectations) |
| GET | `/purchase-requests/{id}/documents` | périmètre | Pièces jointes |

```http
POST /api/v1/purchase-requests
Idempotency-Key: 6f0c1d1a-…
Content-Type: application/json

{
  "subject": "5 ordinateurs portables",
  "justification": "Renouvellement des postes obsolètes du service informatique",
  "categoryId": "c1a2…",
  "agencyId": "a1…",
  "serviceId": "s1…",
  "priority": "NORMALE",
  "estimatedBudget": 12500000.00,
  "lines": [
    {
      "itemId": "i-lap…",
      "designation": "Ordinateur portable Lenovo ThinkPad E14",
      "quantity": 5,
      "unit": "UNITE",
      "characteristics": "i5 / 16 Go / 512 Go SSD",
      "estimatedPrice": 2500000.00
    }
  ]
}
```

```json
// 201 Created
{
  "id": "7d2f…",
  "requestNumber": null,
  "status": "BROUILLON",
  "subject": "5 ordinateurs portables",
  "estimatedBudget": 12500000.00,
  "linesTotal": 12500000.00,
  "priority": "NORMALE",
  "requestDate": "2026-10-01",
  "requester": { "id": "…", "firstName": "Toky", "lastName": "Rakoto" },
  "agency": { "id": "…", "code": "TOL", "name": "Agence de Tôlagnaro" },
  "service": { "id": "…", "code": "INFO", "name": "Informatique" },
  "category": { "id": "…", "code": "INFO", "label": "Matériel informatique" },
  "lines": [ … ],
  "version": 0,
  "createdAt": "2026-10-01T09:15:00+03:00"
}
```

## 5.7 Validation

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| GET | `/approvals/pending` | RESPONSABLE, ADMIN | File d'attente du validateur connecté (`?agencyId=&level=&sort=`) |
| GET | `/purchase-requests/{id}/approvals` | périmètre | Historique des niveaux |
| POST | `/approvals/{id}/approve` | RESPONSABLE | `{comment?}` → approuve le niveau |
| POST | `/approvals/{id}/reject` | RESPONSABLE | `{comment}` obligatoire (≥ 10 car.) |

Réponses : `200` avec la demande mise à jour et le statut résultant. Contrôles : validateur ≠ demandeur (`SELF_VALIDATION`), décision encore `EN_ATTENTE` (`CONFLICT`), périmètre agence.

## 5.8 Devis

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| GET | `/purchase-requests/{id}/quotes` | périmètre | Devis de la demande |
| POST | `/purchase-requests/{id}/quotes` | GESTIONNAIRE | Ajoute un devis (`supplierId`, `amount`, `leadTimeDays`, `receivedOn`, `comment`, `documentId?`) |
| PUT | `/quotes/{id}` | GESTIONNAIRE | Modifie tant que `RECU` |
| DELETE | `/quotes/{id}` | GESTIONNAIRE | Supprime tant que `RECU` et demande non commandée |
| GET | `/purchase-requests/{id}/quotes/comparison` | périmètre | Tableau comparatif enrichi |
| POST | `/quotes/{id}/retain` | GESTIONNAIRE | Retient l'offre, écarte les autres, crée la commande préparée |

```json
// GET /purchase-requests/{id}/quotes/comparison
{
  "requestId": "7d2f…",
  "estimatedBudget": 12500000.00,
  "lowestAmount": 10500000.00,
  "shortestLeadTime": 10,
  "quotes": [
    {
      "id": "q1…", "supplier": { "id": "…", "companyName": "Fournisseur A" },
      "amount": 10500000.00, "leadTimeDays": 15, "status": "RECU",
      "diffToLowest": 0.00, "diffToShortestLeadTime": 5,
      "budgetGap": -2000000.00, "documentsCount": 1
    },
    { "…": "idem pour B et C" }
  ]
}
```

## 5.9 Commandes

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| GET | `/purchase-orders` | périmètre | Filtres `q`, `status`, `supplierId`, `requestId`, `from`, `to` |
| POST | `/purchase-orders` | GESTIONNAIRE | `{quoteId, expectedDelivery?, lines?}` — si `lines` absent, recopie la demande |
| GET | `/purchase-orders/{id}` | périmètre | Détail + avancement de réception par ligne |
| PUT | `/purchase-orders/{id}` | GESTIONNAIRE | Modifie les lignes si `PREPAREE` |
| POST | `/purchase-orders/{id}/send` | GESTIONNAIRE | `PREPAREE` → `ENVOYEE` |
| POST | `/purchase-orders/{id}/confirm` | GESTIONNAIRE | `ENVOYEE` → `CONFIRMEE` |
| POST | `/purchase-orders/{id}/cancel` | GESTIONNAIRE, ADMIN | → `ANNULEE` (aucune réception) |
| POST | `/purchase-orders/{id}/close` | GESTIONNAIRE, ADMIN | `LIVREE` → `CLOTUREE` |
| GET | `/purchase-orders/{id}/document` | périmètre | PDF du bon de commande (P1) |

> **Implémenté en S5-S6** : la commande naît de `POST /quotes/{id}/retain` (pas de `POST /purchase-orders` nu : une commande sans devis retenu n'a pas de sens métier et contournerait la garde budgétaire). `PUT /purchase-orders/{id}` (édition des lignes en `PREPAREE`) reste **non implémenté** — P1 reporté ; en cas de besoin, annuler puis ressélectionner le devis. Le PDF est rendu par OpenPDF, dans la transaction de lecture (les associations sont chargées).

```json
// GET /purchase-orders/{id}
{
  "id": "po1…",
  "orderNumber": "BC-2026-0012",
  "status": "LIVREE_PARTIELLEMENT",
  "orderDate": "2026-10-01",
  "expectedDelivery": "2026-10-16",
  "totalAmount": 10500000.00,
  "supplier": { "id": "…", "companyName": "Fournisseur A" },
  "request":   { "id": "7d2f…", "requestNumber": "DA-2026-00125" },
  "lines": [
    {
      "id": "l1…", "designation": "Chaise", "quantity": 10,
      "unitPrice": 1050000.00, "lineAmount": 10500000.00,
      "receivedQuantity": 6, "remainingQuantity": 4
    }
  ],
  "receiptProgress": 0.6,
  "receptions": [ { "id": "r1…", "receptionNumber": "BR-2026-0007", "date": "2026-10-15" } ]
}
```

## 5.10 Réceptions

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| GET | `/purchase-orders/{id}/receptions` | périmètre | Réceptions de la commande |
| GET | `/purchase-orders/{id}/receipt-progress` | périmètre | Avancement par ligne (`ordered`/`received`/`remaining`), ratio global, réceptions |
| POST | `/purchase-orders/{id}/receptions` | GESTIONNAIRE | Enregistre une réception (partielle ou complète) |
| GET | `/receptions/{id}` | périmètre | Détail |
| POST | `/receptions/{id}/cancel` | ADMIN | Annule et recalcule (P2) |
| GET | `/receptions/{id}/document` | périmètre | PV de réception PDF (P1) |

> **Implémenté en S7** : `POST /purchase-orders/{id}/receptions` verrouille la commande en écriture (concurrence), calcule le restant à partir des réceptions non annulées et refuse tout dépassement en `422 RECEPTION_EXCEDENTAIRE` avec `fieldErrors["lines[i].quantityReceived"]`. `POST /receptions/{id}/cancel` (P2) reste **non implémenté** : l'annulation d'une réception n'était pas nécessaire au parcours de démonstration, et elle demande un recalcul complet des statuts de commande et de demande.

```http
POST /api/v1/purchase-orders/po1…/receptions
{
  "receptionDate": "2026-10-15",
  "deliveryNoteNo": "BL-2026-0456",
  "observations": "Livraison partielle, 4 chaises restantes annoncées pour fin octobre",
  "lines": [
    { "orderLineId": "l1…", "quantityReceived": 6, "condition": "NEUF", "observations": "Emballage conforme" }
  ]
}
```

```json
// 201 Created — la commande reste LIVREE_PARTIELLEMENT
{
  "id": "r1…", "receptionNumber": "BR-2026-0007",
  "status": "PARTIELLE",
  "order": { "id": "po1…", "orderNumber": "BC-2026-0012", "status": "LIVREE_PARTIELLEMENT" },
  "lines": [
    { "orderLineId": "l1…", "orderedQuantity": 10, "quantityReceived": 6, "remainingQuantity": 4 }
  ]
}
```

Erreur d'excédent :

```json
// 422
{
  "code": "RECEPTION_EXCEDENTAIRE",
  "title": "Quantité reçue supérieure au restant",
  "detail": "Ligne « Chaise » : 4 restantes, 6 saisies.",
  "status": 422,
  "fieldErrors": [{ "field": "lines[0].quantityReceived", "message": "Maximum 4" }]
}
```

## 5.11 Affectations et parc

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| GET | `/assignments` | périmètre | Filtres `q`, `status`, `userId`, `serviceId`, `agencyId`, `condition`, `categoryCode` |
| POST | `/assignments` | GESTIONNAIRE | `{receptionLineId, assetName?, inventoryNumber?, userId?, serviceId?, condition?, assignedOn?, notes?}` |
| GET | `/assignments/{id}` | périmètre | Détail + cycle de vie (demande → commande → réception → affectations) |
| POST | `/assignments/{id}/revoke` | GESTIONNAIRE | `{reason}` → `REVOQUEE` |
| POST | `/assignments/{id}/reassign` | GESTIONNAIRE | `{userId?, serviceId?, condition?, notes?}` → ancienne `REVOQUEE`, nouvelle `ACTIVE` avec le même numéro |
| GET | `/assignments/assignable-lines?q=` | GESTIONNAIRE | Lignes réceptionnées encore affectables (reçu − inventorié) |
| GET | `/assignments/summary?orderId=` | périmètre | Reçu / affecté / restant par ligne de réception |
| GET | `/directory/users?q=` | authentifié | Annuaire minimal pour les sélecteurs de détenteur |

À la création sans `inventoryNumber`, le serveur propose le suivant : `<préfixe catégorie>-<année>-<séquence 3>` (`INFO-2026-015`, `MOB-2026-004`), séquence distincte par préfixe.

> **Implémenté en S8** : l'affectation part d'une **ligne de réception** (`receptionLineId`), pas d'une ligne de commande — c'est la seule source qui garantit qu'une unité a bien été livrée, et le quota par ligne (unités distinctes inventoriées ≤ quantité reçue) en découle. `POST /assignments/{id}/return` (retour avec état) et `GET /assets/stats` (S9) restent **non implémentés** : `revoke` couvre le retour simple, les statistiques arrivent avec le tableau de bord.

## 5.12 Documents

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| POST | `/documents` | selon l'entité | `multipart/form-data` : `file`, `entityType`, `entityId`, `docType` |
| GET | `/documents/{id}` | périmètre de l'entité | Métadonnées |
| GET | `/documents/{id}/content` | périmètre | Flux binaire (`Content-Disposition: attachment`) |
| DELETE | `/documents/{id}` | auteur, ADMIN | Suppression logique |

Contrôles : taille ≤ `settings.document.max.size.mb`, extension et MIME dans la liste blanche, propriété vérifiée (le document hérite des droits de l'entité), nom stocké = UUID + extension (le nom d'origine n'est qu'un métadonnée).

> **Implémenté en S9** : implémentation `StoragePort` locale (`app.storage.local-path`), 10 Mo, liste blanche PDF/JPEG/PNG/WebP/DOCX/XLSX/CSV, somme SHA-256 calculée au dépôt. La suppression est logique (`deleted_at`) et réservée à l'auteur du dépôt ou à un administrateur ; le fichier physique est retiré. `GET /documents?entityType=&entityId=` remplace la liste par entité. Un dépôt S3 reste possible sans toucher au service (nouvelle implémentation de `StoragePort`).

## 5.13 Tableau de bord, recherche, notifications, audit

| Méthode | Chemin | Rôle | Description |
| --- | --- | --- | --- |
| GET | `/dashboard/summary?from=&to=&agencyId=` | authentifié | Les 8 indicateurs du §13 |
| GET | `/dashboard/purchases-by-category` | authentifié | Camembert |
| GET | `/dashboard/purchases-by-agency` | ADMIN, GESTIONNAIRE, AUDITEUR | Barres |
| GET | `/dashboard/purchases-by-month` | authentifié | Courbe 12 derniers mois |
| GET | `/dashboard/purchases-by-supplier` | authentifié | Top 10 |
| GET | `/dashboard/pending` | authentifié | À traiter : validations, réceptions attendues |
| GET | `/search?q=` | authentifié | Recherche globale (numéros, objets, fournisseurs, inventaires) |
| GET | `/notifications` | authentifié | Liste paginée, `?unread=true` |
| GET | `/notifications/unread-count` | authentifié | `{ "count": 3 }` |
| POST | `/notifications/{id}/read` | authentifié | Marque lue |
| POST | `/notifications/read-all` | authentifié | Tout marquer lu |
| GET | `/audit-log?entityType=&entityId=&actorId=&from=&to=&action=` | ADMIN, AUDITEUR | Journal global |
| GET | `/settings` | ADMIN | Paramètres, groupés par catégorie (`WORKFLOW`, `NOTIFICATIONS`, `DOCUMENTS`) |
| PUT | `/settings/{key}` | ADMIN | `{value}` ; type et bornes vérifiés côté serveur (`400 VALIDATION_ERROR`) |
| GET | `/dashboard/export?type=requests%7Corders%7Creceptions%7Cassets&format=xlsx%7Ccsv` | authentifié | Export (P1) |

> **Implémenté en S10** : la recherche globale est portée par `GET /search?q=` (demandes, commandes, fournisseurs, biens, périmètre appliqué, 2 caractères minimum) ; l'écran `/recherche` combine cette recherche rapide et la recherche avancée servie par `GET /purchase-requests` (9 critères : texte, statut, priorité, agence, service, catégorie, fournisseur, période, montants). L'export est disponible en **CSV uniquement** (`GET /exports/requests.csv`, `orders.csv`, `assets.csv`, séparateur `;`, BOM UTF-8 pour Excel) — le format XLSX (Apache POI) et le rapport mensuel PDF (FR-B6) restent non implémentés. Le journal d'audit global est exposé par `GET /audit-log` (ADMIN, AUDITEUR).

> **Paramétrage livré avec S11** : `app_settings` (V10) remplace `workflow_rules`. Quatre clés sont exposées et lues à chaque usage : `workflow.single_level_max_amount` (seuil du premier niveau), `workflow.levels_above_threshold` (1 à 3), `notifications.in_app_enabled` (interrupteur global des alertes), `documents.max_size_mb` (1 à 50). Une valeur invalide est refusée en `400 VALIDATION_ERROR` avec `fieldErrors.value` ; la dernière modification est horodatée et attribuée à son auteur.

```json
// GET /dashboard/summary?from=2026-10-01&to=2026-10-31
{
  "period": { "from": "2026-10-01", "to": "2026-10-31" },
  "requests": { "total": 42, "pending": 7, "validated": 28, "rejected": 4, "draft": 3 },
  "orders": { "inProgress": 9, "delivered": 12, "late": 2 },
  "receptions": { "pending": 5 },
  "totalPurchases": 30700000.00,
  "byCategory": [
    { "code": "INFO",  "label": "Matériel informatique", "amount": 15000000.00 },
    { "code": "MOB",   "label": "Mobilier",              "amount":  8500000.00 },
    { "code": "FOUR",  "label": "Fournitures",           "amount":  3200000.00 },
    { "code": "AUTRE", "label": "Autres équipements",    "amount":  4000000.00 }
  ]
}
```

## 5.14 Matrice endpoint × rôle

| Domaine | ADMIN | DEMANDEUR | RESPONSABLE | GESTIONNAIRE | AUDITEUR |
| --- | --- | --- | --- | --- | --- |
| `/auth/*` | ✔ | ✔ | ✔ | ✔ | ✔ |
| `/users`, `/agencies`, `/services` (écriture) | ✔ | — | — | — | — |
| `/categories`, `/items` (écriture) | ✔ | — | — | — | — |
| `/suppliers` (écriture) | ✔ | — | — | ✔ | — |
| `/purchase-requests` (création, soumission) | ✔ | ✔ | ✔ | ✔ | — |
| `/approvals/*` | ✔ (lecture) | — | ✔ | — | — |
| `/quotes/*` | ✔ | — | — | ✔ | lecture |
| `/purchase-orders/*` | ✔ | lecture | lecture | ✔ | lecture |
| `/receptions/*` | ✔ | lecture | lecture | ✔ | lecture |
| `/assignments/*` | ✔ | lecture (ses biens) | lecture (agence) | ✔ | lecture |
| `/documents` | ✔ | ✔ (ses entités) | lecture | ✔ | lecture |
| `/dashboard/*` | ✔ | ✔ (périmètre) | ✔ (agence) | ✔ | ✔ |
| `/audit-log`, `/settings` | ✔ | — | — | — | audit seulement |

## 5.15 Documentation OpenAPI

- Générée par `springdoc-openapi` (starter MVC + annotations sur les contrôleurs et DTO).
- Exposée sur `/v3/api-docs` et `/swagger-ui.html` **en profil `dev` uniquement**.
- Chaque endpoint porte : résumé, description métier, codes d'erreur possibles, exemple de requête/réponse.
- Export du contrat (`openapi.json`) versionné dans `docs/api/` pour la soutenance et le mémoire.
- Le frontend ne consomme pas de client généré en v1 (coût d'outillage) : les types TypeScript sont écrits à la main dans `lib/api/types.ts`, alignés sur ce document.
