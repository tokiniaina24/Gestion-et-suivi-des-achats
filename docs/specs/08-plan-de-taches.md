# 08 — Plan de tâches ordonné

Le plan est séquencé par **dépendances techniques et valeur livrée** : chaque sprint se termine par une démonstration possible, jamais par une couche à moitié faite. Un sprint = 1 semaine ≈ 5 jours utiles (5 à 5,5 j selon les semaines), développeur seul.

## 8.0 État d'avancement

| Sprint | Charge | État | Preuve |
| --- | --- | --- | --- |
| S0 — Socle | 5 j | **Livré** | Migration V1 appliquée (7 tables, 5 rôles, 27 articles), `GET /api/v1/system/info` → `database.reachable=true`, `problem+json` avec `code`/`traceId`, OpenAPI servi, shell Next + `DataTable`, `npm run build` et `./mvnw verify` verts |
| S1 — Identité | 5 j | **Livré** | V2 appliquée (users, user_roles, refresh_tokens) ; login/refresh/logout/me, rotation des jetons, verrouillage à 5 échecs ; 6 endpoints utilisateurs protégés par rôle ; 401/403 en `problem+json` ; écran de connexion + `proxy.ts` + changement de mot de passe ; `AuthApiTest` (4 cas) et `ProjetGestApplicationTests` verts |
| S2 — Référentiels | 5,5 j | **Livré** | CRUD catégories/articles/fournisseurs/agences/services (lecture pour tous, écriture ADMIN, fournisseurs ADMIN + GESTIONNAIRE) ; suppression logique avec garde (catégorie non vide refusée en 409) ; écrans utilisateurs (création avec mot de passe temporaire, rôles, statut, réinitialisation), articles, catégories, fournisseurs, agences & services ; `CatalogApiTest` + `AuthApiTest` = 8 tests verts |
| S3 — Demandes | 5,5 j | **Livré** | V3 (demandes, lignes, validations, numérotation, règles de workflow, audit) ; création/modification/suppression de brouillon, soumission numérotée `DA-AAAA-NNNNN`, génération des niveaux de validation selon le seuil, périmètre demandeur/responsable/gestionnaire ; liste filtrable (URL), détail ; `RequestApiTest` (4 cas) — 12 tests verts au total |
| S4 — Validation | 5,5 j | **Livré** | file d'attente par périmètre, approbation par niveau, rejet motivé (≥ 10 car.), séparation des tâches (auto-validation 422, un validateur par niveau), timeline d'audit ; formulaire de demande multi-lignes (brouillon ou soumission directe), écran de validation, détail enrichi ; `WorkflowApiTest` (dont parcours complet) |
| S5 — Devis | 5 j | **Livré** | devis par fournisseur (unicité), comparaison (meilleur prix, délai, écarts, budget), sélection → statuts RETENU/ECARTE, création de la commande préparée `BC-AAAA-NNNN` avec répartition au centime des prix par ligne, garde de dépassement budgétaire ; panneau devis + bloc commande dans le détail |
| S6 — Commandes | 5 j | **Livré** | liste filtrée (statut, période, fournisseur, demande) avec périmètre par rôle ; transitions `envoyer / confirmer / annuler / clôturer` gardées par état ; bon de commande PDF (OpenPDF 2.0.3) téléchargé avec le jeton en en-tête ; écran `/commandes` + fiche détail ; `WorkflowApiTest` étendu (envoi, confirmation, refus 409, PDF) |
| S7 — Réceptions | 5 j | **Livré** | V5 (`receptions`, `reception_lines`), numérotation `BR-AAAA-NNNN` ; réception partielle/totale avec verrou pessimiste sur la commande, refus du dépassement du restant (422 + `fieldErrors`), statuts `LIVREE_PARTIELLEMENT`/`LIVREE`, demande `RECEPTIONNEE` à la livraison complète ; avancement par ligne et global dans le payload commande ; formulaire de réception pré-rempli, liste des PV ; procès-verbal PDF (OpenPDF) ; `WorkflowApiTest` couvre 1/2, dépassement, 2/2 |
| S8 — Affectations | 5 j | **Livré** | V6 (`assignments`), numérotation d'inventaire par catégorie (`INFO-2026-001`) ; affectation depuis une ligne réceptionnée avec quota (unités distinctes ≤ reçues), numéro unique actif (index partiel), révocation et réaffectation journalisées ; parc filtrable (recherche, statut, état), fiche bien avec cycle de vie complet ; annuaire utilisateurs pour les sélecteurs ; `WorkflowApiTest` couvre affectation, quota, révocation, historique |
| S9 — Documents & pilotage | 5,5 j | **Livré** | V7 (`documents`) + `StoragePort` local (UUID + extension, SHA-256, liste blanche MIME, 10 Mo) ; upload/liste/téléchargement/suppression logique avec droits hérités de l'entité, suppression réservée à l'auteur ou à l'admin ; agrégats `/dashboard/summary`, `purchases-by-month`, `purchases-by-supplier`, `pending` en SQL, cache mémoire 60 s, périmètre par rôle ; tableau de bord 8 KPI, courbe 6 mois, catégories, top fournisseurs, filtres période/agence ; panneau Documents sur demande et commande ; `DocumentDashboardApiTest` |
| S10 — Recherche & notifications | 5 j | **Livré** | V8 (`notifications`) ; émission dans la transaction métier (soumission → responsables, décision → demandeur, validation → gestionnaires, confirmation → réception attendue), compteur + panneau + marquage lu (polling 60 s) ; recherche globale (demandes, commandes, fournisseurs, biens) et recherche avancée à 9 critères avec filtres dans l'URL et retrait individuel ; export CSV (demandes, commandes, parc) avec jeton en en-tête ; journal d'audit filtrable réservé ADMIN/AUDITEUR ; `Sprint10ApiTest` |
| S11 | 5,5 j | **Livré** | E2E Playwright du parcours complet (demande → affectation, ~12 s) ; jeu de 50 000 demandes + index trigram `V9` et mesure p95 < 400 ms ; en-têtes de sécurité (CSP, HSTS, frame-options, permissions-policy), limitation des tentatives de connexion (10/min, 429) ; paramétrage applicatif `V10` (`app_settings`, écran `/administration/parametres`, seuil de validation, notifications et taille des pièces jointes réellement branchés) ; `docs/specs/13-recette.md` (tests, perf, sécurité, dette) et `docs/demo/soutenance.md` |

## 8.1 Règles de séquencement

1. **Le socle avant tout** : migrations, gestion d'erreurs et client API sont posés une seule fois (S0) ; les reprendre plus tard coûte le triple.
2. **Vertical d'abord** : à chaque sprint, on traverse la base, l'API et l'écran pour un même besoin — pas de sprint « tout le backend ».
3. **Les dépendances métier imposent l'ordre** : une demande doit exister avant un devis, un devis avant une commande, une réception avant une affectation.
4. **Le risque en premier** : les points incertains (JWT + cookies, calcul du restant, PDF, Spring Boot 4) sont traités tôt, pas en fin de stage.
5. **Rien n'est « fini » sans test** : le critère de fin inclut le test automatisé du scénario, pas seulement l'écran qui s'affiche.

## 8.2 Ordre d'exécution — sprint par sprint

### S0 — Socle technique — l'application démarre, se connecte à la base, affiche un écran vide mais propre

**Charge : 5 j** · Démo de fin de sprint : Squelette de navigation et page vide propre (la connexion arrive en S1)

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T0.1` | Conventions de dépôt et documentation de démarrage | NFR-22, NFR-23 | — | 0,5 j | P0 | README dev, `.env.example`, branches, format de commit |
| 2 | `T0.2` | PostgreSQL, Flyway et profils Spring | NFR-19, 04 | T0.1 | 1 j | P0 | `compose.yaml` corrigé, migration `V1__reference.sql` (référentiels) appliquée, profils dev/test/prod |
| 3 | `T0.3` | Socle API : erreurs RFC 9457, pagination, OpenAPI | NFR-17, NFR-21, 05 | T0.2 | 1,5 j | P0 | `GlobalExceptionHandler`, `PageResponse`, Swagger UI en dev |
| 4 | `T0.4` | Socle front : providers, layout, client API, DataTable | NFR-24…28, 06 | T0.1 | 2 j | P0 | Shell navigable, TanStack Query, `DataTable` paginé, états vide/erreur |

*Cumul à la fin de S0 : 5 j de développement.*

### S1 — Identité — on peut se connecter et gérer les comptes

**Charge : 5 j** · Démo de fin de sprint : Connexion, `/auth/me`, liste des utilisateurs

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T1.1` | Schéma identité : users, roles, agencies, services, refresh_tokens | FR-U1, FR-R1…R3 | T0.2 | 1 j | P0 | Migration `V2__identity.sql` + seed rôles/agence/services |
| 2 | `T1.2` | Authentification JWT : login, refresh, logout, me, mot de passe | FR-A1…A6 | T1.1, T0.3 | 2 j | P0 | Endpoints `/auth/*`, filtre JWT, verrouillage 5 échecs |
| 3 | `T1.3` | API utilisateurs, rôles et périmètre | FR-U1…U5 | T1.2 | 1 j | P0 | CRUD utilisateurs, `@PreAuthorize`, `ScopeGuard` |
| 4 | `T1.4` | Front : page de connexion, contexte d'auth, garde de routes | FR-A1…A3, FR-A6 | T0.4, T1.2 | 1 j | P0 | `/login` fonctionnel, `proxy.ts`, refresh silencieux |

*Cumul à la fin de S1 : 10 j de développement.*

### S2 — Référentiels — les données de base existent

**Charge : 5,5 j** · Démo de fin de sprint : Créer un article et un fournisseur

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T2.1` | Front : administration des utilisateurs | FR-U1…U3, FR-AD3 | T1.4, T1.3 | 1,5 j | P0 | Liste filtrable, création (mot de passe temporaire), édition des rôles |
| 2 | `T2.2` | Catégories et articles (API + écrans) | FR-R4…R7 | T2.1 | 1,5 j | P0 | CRUD, seed des 27 articles du brief, désactivation |
| 3 | `T2.3` | API fournisseurs et catégories associées | FR-R8, FR-R10, FR-R11 | T1.2 | 1 j | P0 | CRUD, unicité raison sociale, suppression protégée |
| 4 | `T2.4` | Front : liste et fiche fournisseur | FR-R8, FR-R9 | T2.3, T0.4 | 1 j | P1 | Fiche + historique d'achats |
| 5 | `T2.5` | Agences et services (API + écrans d'administration) | FR-R1…R3 | T2.1 | 0,5 j | P1 | CRUD simples, désactivation |

*Cumul à la fin de S2 : 15,5 j de développement.*

### S3 — Demandes — on crée et on consulte des demandes

**Charge : 5,5 j** · Démo de fin de sprint : Créer une demande brouillon puis la soumettre

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T3.1` | Schéma demandes, lignes et numérotation `DA-AAAA-NNNNN` | FR-D2, FR-D9, 04 | T1.1 | 1 j | P0 | Migration `V3__requests.sql`, `NumberingService` |
| 2 | `T3.2` | API brouillon : création, modification, suppression, règles métier | FR-D1…D3, BR-D1…D6 | T3.1, T2.2 | 1,5 j | P0 | POST/PUT/DELETE + validations, total recalculé |
| 3 | `T3.3` | API liste, filtres et détail des demandes | FR-D8, FR-D9, FR-S2 | T3.2 | 1 j | P0 | Specifications, tri, pagination, périmètre |
| 4 | `T3.4` | API soumission et génération des validations | FR-D5, FR-V3, FR-V5 | T3.3 | 1 j | P0 | `submit()` : numéro + niveau 1 (ou 2 selon seuil) + audit |
| 5 | `T3.5` | Front : liste des demandes, filtres dans l'URL, pagination | FR-D8, FR-S3 | T3.3, T0.4 | 1 j | P0 | Table filtrable, badge de statut, compteur |

*Cumul à la fin de S3 : 21 j de développement.*

### S4 — Validation — un responsable décide, tout est tracé

**Charge : 5,5 j** · Démo de fin de sprint : Valider/rejeter une demande, timeline à jour

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T3.6` | Front : formulaire de demande avec lignes dynamiques | FR-D1, FR-D4 | T3.2, T2.2 | 2 j | P0 | `useFieldArray`, zod, sous-total, brouillon → soumission |
| 2 | `T3.7` | Front : détail, timeline et pièces jointes | FR-D9, FR-H2, FR-H5 | T3.5, T3.4 | 1 j | P0 | En-tête, lignes, budget, frise des événements |
| 3 | `T3.8` | API validation : file d'attente, approbation, rejet, audit | FR-V1…V7 | T3.4 | 1 j | P0 | `/approvals/*`, `SELF_VALIDATION`, journalisation |
| 4 | `T3.9` | Front : file de validation du responsable | FR-V1, FR-V2 | T3.8 | 1 j | P0 | Liste triée par ancienneté/priorité, dialogue de décision |
| 5 | `T3.10` | Tests du workflow de demande (unitaire + intégration) | NFR-20, 09 | T3.8 | 0,5 j | P0 | Transitions, refus, périmètre, renumérotation impossible |

*Cumul à la fin de S4 : 26,5 j de développement.*

### S5 — Devis — on compare et on choisit un fournisseur

**Charge : 5 j** · Démo de fin de sprint : Saisir 3 devis, comparer, retenir

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T4.1` | Schéma et API des devis | FR-Q1, FR-Q2 | T3.8 | 1 j | P0 | CRUD, unicité fournisseur/demande, document associé |
| 2 | `T4.2` | API comparaison et sélection du devis | FR-Q3…Q5, FR-Q7 | T4.1 | 1 j | P0 | `/quotes/comparison`, `retain()` + alerte budget |
| 3 | `T4.3` | Front : saisie des devis et comparaison | FR-Q1…Q4 | T4.1, T3.7 | 1,5 j | P0 | Dialogue d'ajout, tableau comparatif, mise en évidence |
| 4 | `T4.4` | Front : sélection du devis et création de la commande | FR-Q5 | T4.2, T4.3 | 1,5 j | P0 | Bouton « retenir », confirmation, redirection vers la commande |

*Cumul à la fin de S5 : 31,5 j de développement.*

### S6 — Commandes — le bon de commande existe

**Charge : 5 j** · Démo de fin de sprint : Commande générée, PDF téléchargé, statut envoyé

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T5.1` | Schéma commandes et création depuis un devis retenu | FR-C1…C3 | T4.2 | 1 j | P0 | Migration `V4__quotes_orders.sql`, numérotation `BC` |
| 2 | `T5.2` | API statuts de commande et recalcul des totaux | FR-C4…C6, FR-C8 | T5.1 | 1 j | P0 | `send/confirm/cancel/close`, totaux serveur, avancement |
| 3 | `T5.3` | Front : liste et détail de commande | FR-C1…C6 | T5.2, T0.4 | 2 j | P0 | Liste filtrable, détail, actions de statut, avancement |
| 4 | `T5.4` | PDF du bon de commande | FR-C7 | T5.2 | 1 j | P1 | Génération serveur + téléchargement |

*Cumul à la fin de S6 : 36,5 j de développement.*

### S7 — Réceptions — la livraison partielle est gérée

**Charge : 5 j** · Démo de fin de sprint : Réception 6/10 puis 4/10 → commande livrée

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T6.1` | Service de réception partielle et calcul du restant | FR-P1…P5, 03 §3.6 | T5.2 | 1,5 j | P0 | Agrégat SQL, `RECEPTION_EXCEDENTAIRE`, auto-`LIVREE` |
| 2 | `T6.2` | API réceptions et contrôles de concurrence | FR-P1…P5 | T6.1 | 1 j | P0 | `POST /purchase-orders/{id}/receptions`, verrou pessimiste |
| 3 | `T6.3` | Front : formulaire de réception | FR-P1, FR-P4 | T6.2, T5.3 | 1,5 j | P0 | Lignes pré-remplies, restant affiché, états de bien |
| 4 | `T6.4` | Front : avancement de réception et PV | FR-P6, FR-C8 | T6.3 | 1 j | P0 | Barre d'avancement par ligne, PV PDF (P1) |

*Cumul à la fin de S7 : 41,5 j de développement.*

### S8 — Affectations — les biens sont inventoriés

**Charge : 5 j** · Démo de fin de sprint : Affecter les 10 chaises, fiche de parc

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T7.1` | Schéma affectations et numérotation d'inventaire | FR-F2, 03 §3.7 | T6.1 | 1 j | P0 | Migration `V5__receptions_assignments.sql`, `INFO-2026-015` |
| 2 | `T7.2` | API affectation, révocation, retour et unicité | FR-F1, FR-F3…F5 | T7.1 | 1 j | P0 | Contrôles de quantité, index partiel d'unicité |
| 3 | `T7.3` | Front : affectation depuis une ligne réceptionnée | FR-F1…F3 | T7.2, T6.4 | 1,5 j | P0 | Formulaire pré-rempli, numéro proposé, détenteur |
| 4 | `T7.4` | Front : parc et fiche de bien | FR-F6, FR-F7 | T7.3 | 1,5 j | P1 | Liste filtrable, cycle de vie du bien |

*Cumul à la fin de S8 : 46,5 j de développement.*

### S9 — Documents et pilotage — pièces jointes et tableau de bord

**Charge : 5,5 j** · Démo de fin de sprint : Upload d'un devis, tableau de bord du mois

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T8.1` | Stockage et API documents (upload, download, suppression) | FR-DOC1…DOC3, NFR-05 | T1.2 | 1,5 j | P0 | `StoragePort`, local + S3, contrôle d'accès hérité |
| 2 | `T8.2` | Front : composant de gestion des pièces jointes | FR-DOC1…DOC3 | T8.1, T3.7 | 1 j | P0 | Upload drag & drop, liste, suppression |
| 3 | `T9.1` | API tableau de bord (agrégats SQL + cache) | FR-B1…B3, NFR-11 | T6.2 | 1,5 j | P0 | `/dashboard/*`, filtres période/agence, cache 60 s |
| 4 | `T9.2` | Front : tableau de bord KPI et graphiques | FR-B1…B3, FR-B6 | T9.1, T0.4 | 1,5 j | P0 | 8 KPI, 4 graphiques, filtres |

*Cumul à la fin de S9 : 52 j de développement.*

### S10 — Recherche, notifications et exports — l'outil devient confortable

**Charge : 5 j** · Démo de fin de sprint : Recherche « DA-2026-00125 », notification reçue

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T8.3` | Recherche globale et recherche avancée | FR-S1, FR-S2 | T9.1 | 1,5 j | P1 | Barre supérieure, page `/recherche`, 9 critères |
| 2 | `T10.4` | Notifications in-app | FR-N1, FR-N2 | T3.8 | 1,5 j | P1 | Table + panneau, compteur, marquage lu |
| 3 | `T9.3` | Export Excel/CSV des listes et agrégats | FR-B4 | T9.1 | 1 j | P1 | Apache POI, colonnes alignées sur l'écran |
| 4 | `T10.6` | Journal d'audit consultable | FR-H3 | T3.8 | 1 j | P1 | Écran filtrable (entité, acteur, action, période) |

*Cumul à la fin de S10 : 57 j de développement.*

### S11 — Durcissement et livraison — le projet est soutenable

**Charge : 5,5 j** · Démo de fin de sprint : Parcours complet en E2E + démo chronométrée

| Ordre | ID | Tâche | Réf. | Dépend de | Charge | Prio | Livrable |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `T10.1` | Tests E2E Playwright du parcours complet | 09, NFR-23 | T7.3, T6.3 | 1,5 j | P0 | Scénario DA → devis → commande → réception → affectation |
| 2 | `T10.2` | Performance : index, N+1, EXPLAIN, jeu de 50 000 demandes | NFR-09…12 | T9.1 | 1 j | P1 | p95 < 400 ms mesuré et documenté |
| 3 | `T10.3` | Durcissement sécurité (en-têtes, uploads, limitation) | NFR-01…08 | T8.1 | 1 j | P1 | Checklist OWASP, tests 401/403/404 |
| 4 | `T10.5` | Documentation finale : README, OpenAPI, UML, manuel | 21 | T10.1 | 1 j | P1 | Package de livraison + diagrammes pour le mémoire |
| 5 | `T10.7` | Jeu de démonstration, scénario de soutenance, PowerPoint | 21, 22 | T10.1 | 1 j | P1 | Données crédibles + script de démo de 10 min |

*Cumul à la fin de S11 : 62,5 j de développement.*

## 8.3 Charge et jalons

| Jalon | Fin | Cumul de charge | Ce qui est démontrable |
| --- | --- | --- | --- |
| J1 — Socle | S0 | 5 j | Squelette de navigation et page vide propre |
| J2 — Identité et référentiels | S2 | 15,5 j | Créer un article et un fournisseur |
| J3 — Demande et validation | S4 | 26,5 j | Valider/rejeter une demande, timeline à jour |
| J4 — Devis et commande | S6 | 36,5 j | Commande générée, PDF téléchargé, statut envoyé |
| J5 — Réception et affectation (cœur du brief §19) | S8 | 46,5 j | Affecter les 10 chaises, fiche de parc |
| J6 — Pilotage et confort | S10 | 57 j | Recherche « DA-2026-00125 », notification reçue |
| J7 — Livraison | S11 | 62,5 j | Parcours complet en E2E + démo chronométrée |

**Total planifié (P0 + P1) : 62,5 jours** de développement, hors mémoire, réunions et imprévus.
**Extensions P2, hors engagement : 7,5 jours** supplémentaires.

Si la date de soutenance tombe plus tôt, l'ordre de coupe est : `T2.4`, `T7.4`, `T8.3`, `T9.3`, `T10.6`, puis les PDF (`T5.4`, `T6.4`) — soit environ 7 jours. **On ne coupe jamais** `T10.1` (E2E) ni les tests du workflow : ce sont eux qui prouvent que le système fonctionne.

## 8.4 Chemin critique

```
T0.2 → T0.3 → T1.2 → T3.2 → T3.4 → T3.8 → T4.1 → T4.2 → T5.1 → T5.2 → T6.1 → T6.2 → T7.1 → T7.2 → T10.1
        (socle)   (auth)  (demandes)  (validation)  (devis)  (commande)  (réception)  (affectation) (E2E)
```

Toute tâche de ce chemin retarde la soutenance. Les tâches hors chemin critique (`T2.4`, `T2.5`, `T7.4`, `T8.2`, `T9.2`, `T9.3`, `T10.6`) peuvent être décalées d'un sprint sans conséquence sur le parcours principal.

**Parallélisation possible** (si un second développeur rejoint) : à partir de S5, une personne prend `purchasing` (devis → affectations) et l'autre `catalog`/`dashboard`/`documents`. Les deux ne doivent jamais toucher la même migration Flyway le même jour.

## 8.5 Extensions (P2, après la soutenance ou si avance)

| ID | Tâche | Réf. | Charge |
| --- | --- | --- | --- |
| `T11.1` | Notifications par email (SMTP, port `NotificationSender`) | FR-N4 | 1,5 j |
| `T11.2` | Notifications temps réel WebSocket | FR-N3 | 1 j |
| `T11.3` | QR Code des biens (étiquette PDF) | 20 | 1 j |
| `T11.4` | Duplication d'une demande | FR-D7 | 0,5 j |
| `T11.5` | Alerte d'échéance de livraison | FR-N5 | 1 j |
| `T11.6` | Rapport mensuel PDF « achats du mois » | FR-B6 | 1 j |
| `T11.7` | Comparaison de période (variation %) sur le tableau de bord | FR-B5 | 0,5 j |
| `T11.8` | Annulation d'une réception | FR-P7 | 1 j |

## 8.6 Définition de « terminé » (DoD)

Une tâche n'est cochée que si **tous** ces points sont vrais :

- [ ] Le comportement demandé fonctionne de bout en bout (base → API → écran).
- [ ] Les règles métier référencées (`FR-*`, `BR-*`) sont implémentées **côté serveur**.
- [ ] Les cas d'erreur sont gérés avec un code stable du doc 05 et un message en français.
- [ ] Les autorisations sont testées (401, 403, 404 hors périmètre).
- [ ] Au moins un test automatisé couvre le cas nominal et un cas d'erreur.
- [ ] La migration Flyway est versionnée et rejoue à vide sans erreur.
- [ ] Aucun `TODO` non référencé, aucun `console.log` / `System.out.println` résiduel.
- [ ] `mvn verify` et `npm run lint && npm run build` passent.
- [ ] L'écran est utilisable au clavier et à 375 px de large.
- [ ] La démo du sprint est possible sans manipulation manuelle de la base.

## 8.7 Risques de planning

| Risque | Probabilité | Effet | Parade |
| --- | --- | --- | --- |
| Écosystème Spring Boot 4 immature (springdoc, MapStruct) | Moyenne | Blocage de T0.3 | Tester dès le premier jour ; fallback `openapi.yaml` statique et mappers manuels |
| Sous-estimation de la réception partielle | Moyenne | Retard de S7 | Prototype SQL du restant dès S3 (`T3.3`), test unitaire avant l'écran |
| Périmètre qui gonfle (« et si on ajoutait… ») | Élevée | Retard global | Tout ajout passe en P2 ; le backlog P0/P1 est gelé après S4 |
| Données de démonstration pauvres | Moyenne | Démo peu convaincante | `T10.7` dédiée, prévue dès S6 (jeu réaliste de 40 demandes) |
| Temps absorbé par le mémoire | Élevée | Sprints S10-S11 compressés | La documentation (T10.5) réutilise directement les docs 03/04/05 |
