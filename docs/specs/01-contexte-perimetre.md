# 01 — Contexte, périmètre et exigences non fonctionnelles

## 1.1 Contexte

Dans une organisation multi-agences (le brief cite l'agence de Tôlagnaro), les achats se traitent aujourd'hui par échanges informels et fichiers dispersés : l'expression du besoin n'est pas tracée, les devis se comparent à la main, personne ne sait si une commande de 10 chaises a été livrée en totalité, et les biens affectés ne sont rattachés à aucun inventaire.

L'application à développer couvre **le cycle complet d'une acquisition**, de l'expression du besoin à l'affectation du bien, avec une traçabilité de bout en bout.

## 1.2 Acteurs

| Acteur | Rôle dans le processus | Compte |
| --- | --- | --- |
| Demandeur | Exprime un besoin, suit ses demandes, joint les pièces | Oui |
| Responsable | Valide ou rejette les demandes de son périmètre | Oui |
| Gestionnaire achats | Consulte les fournisseurs, saisit les devis, choisit, passe commande, réceptionne, affecte | Oui |
| Administrateur | Paramètre l'application, gère utilisateurs, rôles, agences, services, référentiels | Oui |
| Direction / auditeur | Consulte tableaux de bord, rapports et historique (lecture) | Optionnel (rôle `AUDITEUR`, P2) |

Les rôles exacts au-delà des trois premiers ne figurent pas dans le brief (section coupée) ; voir **A-03** dans le document 10.

## 1.3 Objectifs mesurables

| Objectif | Indicateur cible |
| --- | --- |
| Centraliser les demandes | 100 % des demandes saisies dans l'application, 0 demande traitée hors outil |
| Réduire le délai de traitement | Délai moyen demande → commande mesuré et affiché sur le tableau de bord |
| Tracer chaque étape | 100 % des transitions d'état présentes dans `historique`, avec acteur et horodatage |
| Fiabiliser les réceptions | Quantité restante calculée par le système, aucune réception au-delà du commandé |
| Rendre les biens localisables | Tout bien affecté possède un numéro d'inventaire unique et un détenteur courant |

## 1.4 Périmètre

### Dans le périmètre v1 (niveau L3)

1. Authentification et gestion des utilisateurs / rôles.
2. Référentiels : agences, services, catégories, articles, fournisseurs.
3. Demandes d'achat (création, soumission, suivi, pièces jointes).
4. Workflow de validation (1 ou 2 niveaux selon le montant).
5. Devis fournisseurs et comparaison.
6. Commandes et leurs statuts.
7. Réceptions partielles ou complètes, avec calcul du restant.
8. Affectation des biens et inventaire.
9. Documents joints à chaque étape.
10. Historique / journal d'audit.
11. Tableau de bord et indicateurs.
12. Recherche et filtres transverses.
13. API REST documentée.

### Hors périmètre v1 (voir doc 10)

- Application mobile native (l'API REST est conçue pour la rendre possible).
- Signature électronique qualifiée.
- Comptabilité / rapprochement budgétaire automatisé (le budget est **estimatif et informatif**, pas un contrôle comptable).
- Gestion des stocks et des seuils de réapprovisionnement.
- Appels d'offres formalisés, enchères inversées.
- Multi-devises et conversion.
- Portail fournisseur (les devis sont saisis par le gestionnaire).

## 1.5 Exigences non fonctionnelles

### Sécurité

| ID | Exigence |
| --- | --- |
| NFR-01 | Mots de passe hachés (BCrypt, coût ≥ 10), jamais journalisés ni renvoyés par l'API. |
| NFR-02 | Authentification par JWT court (15 min) + refresh token opéque en cookie `HttpOnly`, `SameSite=Lax`, `Secure` en production. |
| NFR-03 | Autorisation vérifiée **côté serveur** sur chaque endpoint (rôle + périmètre agence/service). |
| NFR-04 | Verrouillage temporaire du compte après 5 échecs consécutifs (15 min). |
| NFR-05 | Uploads : extensions autorisées (`pdf`, `png`, `jpg`, `jpeg`, `xlsx`, `docx`), taille ≤ 10 Mo, type MIME vérifié, nom de fichier stocké non contrôlé par le client. |
| NFR-06 | Téléchargement de document soumis au même contrôle d'accès que l'entité porteuse. |
| NFR-07 | En-têtes de sécurité HTTP (CSP, HSTS en prod, `X-Content-Type-Options`, `Referrer-Policy`), CORS restreint à l'origine du front. |
| NFR-08 | Aucun secret dans le dépôt ; configuration par variables d'environnement. |

### Performance et capacité

| ID | Exigence |
| --- | --- |
| NFR-09 | Temps de réponse p95 < 400 ms sur les listes paginées (50 000 demandes, 200 000 lignes). |
| NFR-10 | Toute liste est paginée (défaut 20, maximum 100) ; aucun endpoint ne renvoie une collection non bornée. |
| NFR-11 | Tableau de bord servi en < 1 s (agrégats SQL + cache 60 s). |
| NFR-12 | Index sur toutes les colonnes de filtre et de tri listées au §14 du brief. |

### Fiabilité et intégrité

| ID | Exigence |
| --- | --- |
| NFR-13 | Toute transition d'état est transactionnelle et journalisée dans la même transaction. |
| NFR-14 | Les numéros métier sont uniques, sans trou, générés en base (table `sequences` + verrou). |
| NFR-15 | Les montants sont en `numeric(15,2)` et les totaux recalculés serveur. |
| NFR-16 | Suppression logique (`deleted_at`) pour les entités référencées par l'historique ; jamais de suppression physique d'une demande validée. |
| NFR-17 | Sauvegarde quotidienne PostgreSQL (pg_dump) documentée dans le README. |

### Maintenabilité

| ID | Exigence |
| --- | --- |
| NFR-18 | Backend : architecture par domaine, pas de logique métier dans les contrôleurs, DTO exposés (jamais d'entité JPA). |
| NFR-19 | Migrations Flyway versionnées, `ddl-auto=validate` en dev/test/prod. |
| NFR-20 | Couverture de tests ≥ 70 % sur les services métier (workflow, réception, numérotation). |
| NFR-21 | OpenAPI généré et exposé sur `/v3/api-docs` + Swagger UI en dev. |
| NFR-22 | Frontend : TypeScript strict, aucune utilisation de `any` non justifiée, lint + build verts en CI. |
| NFR-23 | CI : `mvn verify` (backend) et `npm run lint && npm run build` (frontend) à chaque push. |

### Expérience utilisateur

| ID | Exigence |
| --- | --- |
| NFR-24 | Interface en français, responsive (mobile ≤ 480 px, tablette, bureau ≥ 1280 px). |
| NFR-25 | Accessibilité : navigation clavier, labels associés, contraste AA, focus visible. |
| NFR-26 | Chaque action destructive ou irréversible demande confirmation et indique ses conséquences. |
| NFR-27 | Les erreurs API sont traduites en messages utilisateur compréhensibles, jamais affichées brutes. |
| NFR-28 | États de chargement (skeletons), vides (message + action) et d'erreur (réessayer) sur chaque écran de liste. |

## 1.6 Écarts assumés par rapport au brief

Le brief propose plusieurs options technologiques ; le dépôt impose déjà un choix. Les écarts sont documentés et justifiés.

| # | Brief | Retenu | Justification |
| --- | --- | --- | --- |
| D-1 | HTML5/CSS3/Bootstrap/JS ou React.js | **Next.js 16 + Tailwind v4 + shadcn/Base UI** | Next est un framework React : l'exigence « React.js » est respectée ; le rendu serveur améliore le premier affichage et la protection des routes. Tailwind remplace Bootstrap (déjà en place dans `frontend/`). |
| D-2 | Laravel, Spring Boot, Node ou Django | **Spring Boot 4 / Java 17** | Déjà initialisé ; typage fort, sécurité mature, écosystème JPA/Flyway. |
| D-3 | MySQL ou PostgreSQL | **PostgreSQL** | `backend/compose.yaml` fournit déjà PostgreSQL ; meilleur support JSONB (audit) et des agrégats analytiques. |
| D-4 | « Workflow configurable » | **Configurable par seuils** : 1 niveau ≤ 5 000 000 Ar, 2 niveaux au-delà (paramétrable) | Un moteur de workflow générique (BPMN) est hors de portée d'un stage L3 ; les seuils couvrent le besoin réel et restent paramétrables par l'administrateur. |
| D-5 | Application mobile | **Hors périmètre v1** | L'API REST versionnée rend un client mobile possible sans refonte. |
| D-6 | Signature électronique | **Hors périmètre v1** | Exigence juridique non couverte par un simple hash ; à traiter avec un prestataire. |
| D-7 | Notifications email | **P2** (in-app en v1) | Nécessite un serveur SMTP ; l'architecture laisse un port `NotificationSender` prêt. |

## 1.7 Contraintes

- Développement solo (stage) : 12 sprints d'une semaine, soit 62,5 jours de développement planifiés (doc 08).
- Environnement de dev local : Docker (PostgreSQL), JDK 17, Node ≥ 20.
- Pas d'infrastructure cloud garantie : le stockage de fichiers doit fonctionner en local.
- Le mémoire et la soutenance exigent des diagrammes UML (cas d'utilisation, classes, séquence) : ils sont produits à partir des documents 03, 04 et 05.
