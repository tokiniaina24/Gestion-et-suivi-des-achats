# 02 — Exigences fonctionnelles

Chaque exigence porte un identifiant stable (`FR-…`) utilisé par le plan de tâches (doc 08), l'API (doc 05) et les tests d'acceptation (doc 09).
Priorités : **P0** = obligatoire (soutenance impossible sans), **P1** = attendu, **P2** = avancé / si le temps le permet.

## 2.1 Authentification et session

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-A1 | Un utilisateur s'authentifie par email + mot de passe et obtient une session (access token 15 min + refresh token 7 jours). | P0 |
| FR-A2 | La session se rafraîchit silencieusement ; à expiration du refresh, l'utilisateur est redirigé vers `/login` avec le motif. | P0 |
| FR-A3 | `GET /auth/me` renvoie l'identité, les rôles, l'agence et le service de l'utilisateur connecté. | P0 |
| FR-A4 | Après 5 échecs consécutifs, le compte est verrouillé 15 minutes ; le message reste générique (« identifiants invalides »). | P1 |
| FR-A5 | L'utilisateur peut changer son mot de passe ; un mot de passe initial doit être changé à la première connexion (`mustChangePassword`). | P1 |
| FR-A6 | La déconnexion révoque le refresh token et efface les cookies. | P0 |

**Règles métier**

- BR-A1 : mot de passe ≥ 10 caractères, dont au moins une majuscule, une minuscule et un chiffre.
- BR-A2 : un compte désactivé (`actif = false`) ne peut plus se connecter ni rafraîchir sa session.
- BR-A3 : un utilisateur ne peut modifier que son propre mot de passe (l'administrateur peut le réinitialiser, sans connaître l'ancien).

## 2.2 Utilisateurs, rôles et périmètre

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-U1 | L'administrateur liste, recherche et filtre les utilisateurs (nom, email, rôle, agence, service, actif). | P0 |
| FR-U2 | Il crée un utilisateur (matricule, nom, prénom, email, téléphone, service, agence, rôles) ; un mot de passe temporaire est généré et affiché une seule fois. | P0 |
| FR-U3 | Il modifie un utilisateur, change ses rôles, son agence/service, l'active ou le désactive. | P0 |
| FR-U4 | Un utilisateur ne peut jamais se retirer lui-même le rôle `ADMINISTRATEUR` s'il est le dernier administrateur actif. | P1 |
| FR-U5 | Les données sont filtrées par périmètre : un demandeur voit ses demandes ; un responsable voit celles de son agence ; le gestionnaire et l'administrateur voient tout. | P0 |
| FR-U6 | L'utilisateur consulte et met à jour son profil (téléphone, préférences d'affichage). | P1 |

## 2.3 Référentiels

### Agences et services

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-R1 | CRUD des agences (code, nom, ville, actif) ; suppression logique si des demandes y sont rattachées. | P0 |
| FR-R2 | CRUD des services, rattachés facultativement à une agence. | P0 |
| FR-R3 | Un utilisateur est rattaché à **un** service et **une** agence (une demande hérite de ces valeurs par défaut, modifiables à la création). | P1 |

### Catégories et articles

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-R4 | CRUD des catégories (4 catégories du brief préchargées : Informatique, Mobilier, Fournitures, Autres équipements). | P0 |
| FR-R5 | CRUD des articles : code, libellé, catégorie, unité (`unité`, `lot`, `carton`, `mètre`), actif. | P0 |
| FR-R6 | Les articles du §4 du brief sont préchargés comme jeu de données de démonstration (ordinateur, portable, écran, imprimante, bureau, chaise, papier, toner…). | P0 |
| FR-R7 | Un article désactivé n'est plus proposé à la saisie mais reste lisible dans l'historique. | P1 |

### Fournisseurs

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-R8 | CRUD des fournisseurs : raison sociale, adresse, téléphone, email, personne de contact, numéro d'identification (NIF/STAT), catégories proposées, notes. | P0 |
| FR-R9 | La fiche fournisseur affiche son historique d'achats : demandes, commandes, montants, dernière commande. | P1 |
| FR-R10 | La recherche d'un fournisseur se fait par raison sociale, catégorie ou personne de contact. | P1 |
| FR-R11 | Un fournisseur lié à une commande ne peut pas être supprimé (désactivation uniquement). | P0 |

## 2.4 Demandes d'achat

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-D1 | Un demandeur crée une demande en **brouillon** : objet, catégorie, agence, service, priorité, justification, budget estimatif, lignes d'articles (article ou désignation libre, quantité, unité, caractéristiques, prix estimé). | P0 |
| FR-D2 | Le numéro `DA-AAAA-NNNNN` est attribué **à la soumission**, pas à la création du brouillon (pas de trou de numérotation). | P0 |
| FR-D3 | Le brouillon est modifiable et supprimable ; une demande soumise ne l'est plus (hors retour explicite, voir BR-D5). | P0 |
| FR-D4 | Le demandeur joint des pièces (cahier des charges, pro forma, photo…) au brouillon ou à la demande. | P1 |
| FR-D5 | Le demandeur soumet la demande ; elle passe en `EN_ATTENTE_VALIDATION` et devient non modifiable. | P0 |
| FR-D6 | Le demandeur peut annuler sa demande tant qu'elle n'est pas validée. | P1 |
| FR-D7 | Le demandeur duplique une demande existante en brouillon (cas fréquent des besoins récurrents). | P2 |
| FR-D8 | La liste des demandes est filtrable (numéro, demandeur, agence, service, catégorie, statut, période, montant min/max) et triable. | P0 |
| FR-D9 | Le détail d'une demande affiche l'en-tête, les lignes, le budget estimé, les pièces jointes et la timeline complète. | P0 |
| FR-D10 | Un indicateur visuel signale les demandes en retard (en attente de validation > 5 jours ouvrés). | P2 |

**Règles métier**

- BR-D1 : au moins une ligne, quantité > 0, justification ≥ 20 caractères, budget estimatif > 0.
- BR-D2 : le budget estimatif du header doit être ≥ la somme des lignes ; sinon la création est refusée en `422 BUDGET_EXCEEDED` avec le montant minimal attendu (le serveur ne « corrige » jamais silencieusement un montant budgétaire).
- BR-D3 : une demande ne peut être soumise que par son créateur (ou un administrateur).
- BR-D4 : le numéro est immuable et unique ; format `DA-<année de soumission>-<séquence 5 chiffres>`.
- BR-D5 : un rejet est définitif pour la version soumise ; le demandeur peut créer une nouvelle demande à partir du rejet (duplication, P2).
- BR-D6 : une demande sans ligne d'article identifiée est autorisée (désignation libre) — utile pour les biens non référencés.

## 2.5 Validation

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-V1 | Le responsable dispose d'une file d'attente des demandes de son périmètre, triée par ancienneté et priorité. | P0 |
| FR-V2 | Il approuve ou rejette avec un commentaire ; le rejet exige un motif (≥ 10 caractères). | P0 |
| FR-V3 | Le nombre de niveaux dépend du montant : 1 niveau ≤ seuil, 2 niveaux au-delà (seuil paramétrable, défaut 5 000 000 Ar). | P1 |
| FR-V4 | Chaque décision crée une ligne `validations` et une entrée `historique` ; l'ensemble est append-only. | P0 |
| FR-V5 | L'approbation finale fait passer la demande en `VALIDEE` et notifie le gestionnaire achats. | P0 |
| FR-V6 | L'administrateur peut consulter toutes les validations et l'état d'avancement de chaque demande. | P1 |
| FR-V7 | Un validateur ne peut pas valider sa propre demande (séparation des tâches). | P0 |

## 2.6 Devis et comparaison

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-Q1 | Pour une demande validée, le gestionnaire associe plusieurs fournisseurs et saisit pour chacun : montant, délai (jours), date de réception, document, commentaire. | P0 |
| FR-Q2 | Un même fournisseur ne peut avoir qu'un devis par demande (unicité `demande_id + fournisseur_id`). | P0 |
| FR-Q3 | L'écran de comparaison affiche les devis côte à côte (montant, délai, écart vs meilleur prix, écart vs délai le plus court) et met en évidence le moins-disant et le plus rapide. | P0 |
| FR-Q4 | Le gestionnaire retient un devis ; les autres passent en `ECARTE`. | P0 |
| FR-Q5 | La sélection d'un devis crée une commande **préparée** reprenant les lignes de la demande et le prix unitaire déduit du devis. | P0 |
| FR-Q6 | Un devis peut être marqué expiré après sa date de validité (P2 : champ `date_validite`). | P2 |
| FR-Q7 | Le système signale un devis au-delà du budget estimatif (alerte non bloquante, motif à saisir si maintenu). | P1 |

**Règles métier**

- BR-Q1 : montant > 0, délai ≥ 0, fournisseur actif.
- BR-Q2 : au moins un devis est nécessaire pour passer commande.
- BR-Q3 : après sélection, la demande passe en `COMMANDE_PASSEE`.

## 2.7 Commandes

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-C1 | Une commande naît de la sélection d'un devis ; son numéro `BC-AAAA-NNNN` est attribué à sa création. | P0 |
| FR-C2 | Elle porte : fournisseur, date, demande associée, lignes (article, quantité, prix unitaire), montant total, date de livraison prévue, statut. | P0 |
| FR-C3 | Le montant total est calculé serveur (`Σ quantité × prix unitaire`) et ne peut être saisi. | P0 |
| FR-C4 | Le gestionnaire modifie les lignes tant que la commande est `PREPAREE`. | P1 |
| FR-C5 | Les statuts suivent `PREPAREE → ENVOYEE → CONFIRMEE → LIVREE_PARTIELLEMENT → LIVREE → CLOTUREE`, avec `ANNULEE` possible avant réception. | P0 |
| FR-C6 | Le passage à `LIVREE` est automatique quand toutes les lignes sont intégralement reçues ; `LIVREE_PARTIELLEMENT` dès la première réception partielle. | P0 |
| FR-C7 | La commande génère un bon de commande PDF (P1) téléchargeable. | P1 |
| FR-C8 | La fiche commande affiche l'avancement de réception par ligne (commandé / reçu / restant). | P0 |

## 2.8 Réceptions

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-P1 | Le gestionnaire enregistre une réception : date, commande, lignes reçues (quantité, état), observations, bon de livraison, pièces. | P0 |
| FR-P2 | Le système calcule la quantité restante par ligne et la réception complète automatiquement quand le cumul atteint la quantité commandée. | P0 |
| FR-P3 | Toute réception excédant la quantité restante est refusée (erreur métier explicite, pas 500). | P0 |
| FR-P4 | États de bien proposés : `NEUF`, `BON`, `ENDOMMAGE`, `DEFECTUEUX`. | P0 |
| FR-P5 | Une réception partielle laisse la commande en `LIVREE_PARTIELLEMENT` ; la dernière réception la passe en `LIVREE`. | P0 |
| FR-P6 | La réception génère un procès-verbal (PDF) reprenant quantités et observations. | P1 |
| FR-P7 | Une réception peut être annulée par un administrateur (journalisée), ce qui recalcule les quantités reçues. | P2 |

**Exemple de référence (brief §10)** : commande de 10 chaises → réception 6 → restant 4 → réception 4 → commande `LIVREE` automatiquement.

## 2.9 Affectations et inventaire

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-F1 | Pour les biens durables (informatique, mobilier), le gestionnaire affecte tout ou partie d'une ligne réceptionnée à un utilisateur et/ou un service. | P0 |
| FR-F2 | Chaque bien affecté porte un numéro d'inventaire unique (`INFO-2026-015`, `MOB-2026-004`), proposé automatiquement et modifiable s'il est unique. | P0 |
| FR-F3 | L'affectation enregistre : bien, numéro d'inventaire, utilisateur, service, agence, date, responsable, état. | P0 |
| FR-F4 | Un bien ne peut avoir qu'une affectation active à la fois. | P0 |
| FR-F5 | Le gestionnaire peut révoquer (retour) ou réaffecter un bien ; chaque mouvement est journalisé. | P1 |
| FR-F6 | Une vue « Parc » liste les biens par agence, service, utilisateur, catégorie et état, avec recherche. | P1 |
| FR-F7 | La fiche d'un bien présente son cycle de vie : demande → commande → réception → affectations successives. | P1 |
| FR-F8 | Les biens consommables (fournitures) ne passent pas par l'affectation individuelle ; la réception clôt leur cycle. | P0 |

## 2.10 Documents

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-DOC1 | Téléversement d'un document rattaché à une entité (demande, devis, commande, réception) avec un type (`DEMANDE`, `DEVIS`, `BON_COMMANDE`, `FACTURE`, `BON_LIVRAISON`, `PV_RECEPTION`, `AUTRE`). | P0 |
| FR-DOC2 | Liste, téléchargement et suppression logique des documents d'une entité, avec contrôle d'accès hérité. | P0 |
| FR-DOC3 | Les documents sont consultables depuis la timeline et depuis un onglet « Documents » de la demande. | P1 |
| FR-DOC4 | Génération serveur des PDF : bon de commande, PV de réception, fiche de demande. | P1 |
| FR-DOC5 | Un document envoyé au fournisseur est marqué `envoye_at` (P2). | P2 |

## 2.11 Historique et audit

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-H1 | Toute transition d'état écrit : entité, action, statut avant/après, acteur, horodatage, payload (montants, quantités). | P0 |
| FR-H2 | La timeline d'une demande agrège les événements de ses devis, commandes, réceptions et affectations. | P0 |
| FR-H3 | Un journal global filtrable (entité, acteur, action, période) est accessible aux administrateurs. | P1 |
| FR-H4 | L'historique est en lecture seule : aucune API de modification ni de suppression. | P0 |
| FR-H5 | La fiche d'une demande répond aux 9 questions du §22 du brief en un écran. | P0 |

## 2.12 Tableau de bord et rapports

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-B1 | Indicateurs : nombre de demandes, en attente, validées, rejetées, commandes en cours, commandes livrées, réceptions en attente, montant total des achats. | P0 |
| FR-B2 | Répartitions : achats par catégorie, par agence, par période (mois), par fournisseur. | P0 |
| FR-B3 | Filtres du tableau de bord : agence, période, catégorie ; le périmètre de l'utilisateur s'applique toujours. | P0 |
| FR-B4 | Export Excel/CSV des listes (demandes, commandes, réceptions, parc) et des agrégats. | P1 |
| FR-B5 | Comparaison avec la période précédente (variation en %) sur le montant total. | P2 |
| FR-B6 | Rapport « achats du mois » imprimable (PDF). | P2 |

## 2.13 Recherche

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-S1 | Recherche globale (barre supérieure) sur numéros, objets, fournisseurs, demandeurs, numéros d'inventaire. | P1 |
| FR-S2 | Recherche avancée sur les 9 critères du §14 du brief, combinables. | P0 |
| FR-S3 | Les filtres actifs sont visibles, retirables un par un et conservés dans l'URL (partage de lien). | P1 |

## 2.14 Notifications

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-N1 | Notification in-app au validateur à la soumission, au demandeur à la décision, au gestionnaire à la validation, au gestionnaire à la réception attendue. | P1 |
| FR-N2 | Compteur de non-lues + panneau déroulant + marquage lu. | P1 |
| FR-N3 | Diffusion temps réel via WebSocket (fallback polling 60 s). | P2 |
| FR-N4 | Notifications par email (SMTP) sur les mêmes événements. | P2 |
| FR-N5 | Alerte d'échéance : commande dont la date de livraison prévue est dépassée. | P2 |

## 2.15 Administration et paramétrage

| ID | Exigence | Prio |
| --- | --- | --- |
| FR-AD1 | Paramétrage des seuils de validation, du préfixe et du format des numéros, des types de documents autorisés. | P1 |
| FR-AD2 | Consultation de l'état du système (version, migrations appliquées, espace de stockage utilisé). | P2 |
| FR-AD3 | Réinitialisation d'un mot de passe par l'administrateur (mot de passe temporaire à changer). | P1 |

## 2.16 Matrice de traçabilité brief → exigences

| Section du brief | Exigences couvrantes |
| --- | --- |
| §1 Contexte | FR-D1, FR-D8, FR-H2 |
| §2 Objectif général | FR-D5, FR-V5, FR-Q5, FR-C6, FR-P5, FR-F1 |
| §3 Objectifs spécifiques | FR-D1…FR-D10, FR-R8…FR-R11, FR-Q1…FR-Q7, FR-C1…FR-C8, FR-P1…FR-P7, FR-F1…FR-F8, FR-H1…FR-H5, FR-B1…FR-B6 |
| §4 Catégories | FR-R4, FR-R5, FR-R6 |
| §5 Demandes | FR-D1…FR-D10 |
| §6 Workflow | FR-D5, FR-V1…FR-V7, FR-C5, FR-P5, FR-F1 |
| §7 Fournisseurs | FR-R8…FR-R11 |
| §8 Devis | FR-Q1…FR-Q7 |
| §9 Commandes | FR-C1…FR-C8 |
| §10 Réceptions | FR-P1…FR-P7 |
| §11 Affectation | FR-F1…FR-F8 |
| §12 Documents | FR-DOC1…FR-DOC5 |
| §13 Tableau de bord | FR-B1…FR-B6 |
| §14 Recherche | FR-S1…FR-S3 |
| §15 Utilisateurs et droits | FR-U1…FR-U6 |
| §16 Historique | FR-H1…FR-H5 |
| §17 Base de données | Doc 04 |
| §18 Technologies | Doc 01 §1.6, doc 06, doc 07 |
| §19 Fonctionnalités obligatoires | Toutes les P0 des §2.1 à §2.12 |
| §20 Fonctionnalités avancées | FR-DOC4, FR-B4, FR-N3…FR-N5, FR-Q3, FR-C7, FR-P6 |
| §22 Résultat attendu | FR-H5 (écran de synthèse) |
