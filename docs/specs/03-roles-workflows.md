# 03 — Rôles, droits et workflows

## 3.1 Rôles

| Code | Libellé | Description | Portée des données |
| --- | --- | --- | --- |
| `ADMINISTRATEUR` | Administrateur | Paramétrage, utilisateurs, référentiels, accès complet | Toutes agences |
| `DEMANDEUR` | Demandeur | Crée et suit ses demandes, joint les pièces | Ses propres demandes |
| `RESPONSABLE` | Responsable | Valide ou rejette les demandes | Demandes de son agence (ou toutes si `agence_id` nul) |
| `GESTIONNAIRE` | Gestionnaire achats | Devis, commandes, réceptions, affectations, parc | Toutes agences (ou son agence si restreint) |
| `AUDITEUR` | Auditeur *(P2)* | Lecture seule des données, rapports et historique | Toutes agences |

Un utilisateur peut cumuler plusieurs rôles (`user_roles`). Le rôle effectif est l'union des permissions ; en cas de conflit, la permission la plus permissive l'emporte, sauf la règle de séparation des tâches (FR-V7).

> Les rôles `GESTIONNAIRE` et `AUDITEUR` complètent la liste du brief (§15), coupée après « Responsable ». Voir A-03.

## 3.2 Matrice des droits

Légende : **C** créer, **R** lire, **M** modifier, **S** supprimer/désactiver, **X** exécuter une action métier (soumettre, valider, retenir, réceptionner, affecter), **—** interdit.

| Ressource / action | ADMIN | DEMANDEUR | RESPONSABLE | GESTIONNAIRE | AUDITEUR |
| --- | --- | --- | --- | --- | --- |
| Utilisateurs | CRMS | R (soi) | R (soi) | R (soi) | R |
| Rôles, agences, services | CRMS | — | — | R | R |
| Catégories, articles | CRMS | R | R | R | R |
| Fournisseurs | CRMS | R | R | CRMS | R |
| Demandes — créer / modifier brouillon | C | C | C | C | — |
| Demandes — soumettre | X | X (les siennes) | X | X | — |
| Demandes — lire | R (toutes) | R (les siennes) | R (agence) | R (toutes) | R |
| Demandes — annuler | X | X (avant validation) | — | — | — |
| Demandes — valider / rejeter | X | — | X (hors ses demandes) | — | — |
| Devis — saisir / modifier | CRMS | — | — | CRMS | R |
| Devis — retenir | X | — | — | X | — |
| Commandes | CRMS | R (liées à ses demandes) | R (agence) | CRMS + X | R |
| Réceptions | CRMS | R | R | CRMS + X | R |
| Affectations / parc | CRMS | R (ses biens) | R (agence) | CRMS + X | R |
| Documents | CRMS | C/R (ses demandes) | R | CRMS | R |
| Historique | R | R (ses demandes) | R (agence) | R | R |
| Tableau de bord | R | R (périmètre) | R (agence) | R | R |
| Paramètres | RMS | — | — | — | R |
| Exports | R | R (périmètre) | R (agence) | R | R |

**Règles transverses**

- BR-U5 (périmètre) : le filtrage est appliqué dans la requête SQL, jamais après coup en mémoire.
- BR-U7 : un utilisateur dont `agence_id` est nul voit toutes les agences (cas administrateur/gestionnaire central).
- FR-V7 : séparation des tâches — l'auteur d'une demande ne peut pas la valider, même s'il cumule `DEMANDEUR` et `RESPONSABLE`.
- BR-H4 : l'historique et les validations sont en lecture seule pour tous, y compris l'administrateur.

## 3.3 Cycle de vie d'une demande

États issus du brief §6, complétés par `ANNULEE` (annulation par le demandeur avant validation).

```
                ┌──────────────┐
                │  BROUILLON   │◄── création / duplication
                └──────┬───────┘
        soumettre      │      supprimer (brouillon uniquement)
                ┌──────▼───────┐
                │   SOUMISE    │ (transitoire, < 1 s)
                └──────┬───────┘
                       │ notification au responsable
                ┌──────▼────────────────┐
                │ EN_ATTENTE_VALIDATION │
                └───┬───────────────┬───┘
        approuver   │               │  rejeter (motif obligatoire)
        (dernier    │               │
         niveau)    │               ▼
                ┌───▼────┐     ┌─────────┐
                │VALIDEE │     │ REJETEE │──► duplication possible (P2)
                └───┬────┘     └─────────┘
                    │ saisie des devis
                ┌───▼──────────────────────┐
                │ CONSULTATION_FOURNISSEURS│
                └───┬──────────────────────┘
                    │ ≥ 1 devis reçu
                ┌───▼──────────┐
                │ DEVIS_RECUS  │
                └───┬──────────┘
                    │ devis retenu
                ┌───▼──────────────────┐
                │ FOURNISSEUR_RETENU   │
                └───┬──────────────────┘
                    │ commande créée
                ┌───▼──────────────┐
                │ COMMANDE_PASSEE  │
                └───┬──────────────┘
                    │ 1ʳᵉ réception (partielle ou complète)
                ┌───▼──────────┐
                │ RECEPTIONNEE │
                └───┬──────────┘
                    │ affectation réalisée (ou biens consommables)
                ┌───▼──────────┐
                │  AFFECTEE    │
                └───┬──────────┘
                    │ clôture (gestionnaire/admin)
                ┌───▼──────────┐
                │  CLOTUREE    │
                └──────────────┘

  Depuis BROUILLON, SOUMISE ou EN_ATTENTE_VALIDATION : ──► ANNULEE
```

### Transitions autorisées

| # | De | Vers | Acteur | Préconditions | Effets |
| --- | --- | --- | --- | --- | --- |
| T1 | — | `BROUILLON` | Demandeur, Admin, Gestionnaire | ≥ 1 ligne, justification ≥ 20 car., budget > 0 | Création, auteur = utilisateur connecté |
| T2 | `BROUILLON` | `BROUILLON` | Auteur, Admin | — | Modification des lignes/pièces |
| T3 | `BROUILLON` | *supprimé* | Auteur, Admin | Jamais soumise | Suppression physique autorisée (aucune trace à conserver) |
| T4 | `BROUILLON` | `SOUMISE` | Auteur, Admin | Règles BR-D1/BR-D2 satisfaites | Attribue `numero` (`DA-AAAA-NNNNN`), `submitted_at` |
| T5 | `SOUMISE` | `EN_ATTENTE_VALIDATION` | Système | Toujours (immédiat) | Crée `validations` niveau 1 (`EN_ATTENTE`), notifie les validateurs |
| T6 | `EN_ATTENTE_VALIDATION` | `EN_ATTENTE_VALIDATION` | Responsable | Niveau 1 approuvé et 2 niveaux requis | Crée le niveau 2 (`EN_ATTENTE`), notifie le second validateur |
| T7 | `EN_ATTENTE_VALIDATION` | `VALIDEE` | Responsable | Dernier niveau approuvé | `validated_at`, notifie le gestionnaire |
| T8 | `EN_ATTENTE_VALIDATION` | `REJETEE` | Responsable | Motif ≥ 10 car. | `rejected_at`, `motif_rejet`, notifie le demandeur, statut final |
| T9 | `VALIDEE` | `CONSULTATION_FOURNISSEURS` | Gestionnaire | — | Demande figée (lignes verrouillées) |
| T10 | `CONSULTATION_FOURNISSEURS` | `DEVIS_RECUS` | Gestionnaire | ≥ 1 devis `RECU` | — |
| T11 | `DEVIS_RECUS` | `FOURNISSEUR_RETENU` | Gestionnaire | 1 devis `RETENU`, alerte budget traitée | Autres devis `ECARTE` |
| T12 | `FOURNISSEUR_RETENU` | `COMMANDE_PASSEE` | Gestionnaire | Commande `PREPAREE` créée | Notifie les parties |
| T13 | `COMMANDE_PASSEE` | `RECEPTIONNEE` | Gestionnaire | ≥ 1 ligne réceptionnée | Statut commande mis à jour |
| T14 | `RECEPTIONNEE` | `AFFECTEE` | Gestionnaire | Tous les biens durables affectés (ou aucun bien durable) | Crée les `affectations` |
| T15 | `AFFECTEE` | `CLOTUREE` | Gestionnaire, Admin | — | Archive la demande |
| T16 | `BROUILLON`/`SOUMISE`/`EN_ATTENTE_VALIDATION` | `ANNULEE` | Auteur, Admin | Aucune validation approuvée | Notifie les validateurs |

**Interdits explicites**

- Aucun retour arrière (`CLOTUREE` → autre) : la correction passe par une nouvelle demande.
- Pas de transition directe `VALIDEE` → `COMMANDE_PASSEE` sans devis (BR-Q2).
- Une demande `REJETEE` ne peut pas être réanimée.

## 3.4 Cycle de vie d'un devis

| État | Sens | Transitions |
| --- | --- | --- |
| `RECU` | Devis saisi et document reçu | → `RETENU` (sélection) ; → `ECARTE` (un autre retenu) |
| `RETENU` | Offre choisie | Final (aucun retour) |
| `ECARTE` | Offre non retenue | Final |
| `EXPIRE` *(P2)* | Date de validité dépassée | → `ECARTE` |

Règles : un seul `RETENU` par demande (index partiel unique) ; le montant du devis retenu devient le montant de référence de la commande.

## 3.5 Cycle de vie d'une commande

```
PREPAREE ──envoyer──► ENVOYEE ──confirmer──► CONFIRMEE
   │                     │                      │
   │                     │                      ├─ réception partielle ─► LIVREE_PARTIELLEMENT
   │                     │                      │                              │
   │                     │                      │                              ├─ réception totale ─► LIVREE ─► CLOTUREE
   │                     │                      └─ réception totale ──────────────────────────────► LIVREE
   └── annuler ──────────┴──────────────────────► ANNULEE (avant toute réception)
```

| # | De | Vers | Déclencheur | Règle |
| --- | --- | --- | --- | --- |
| C1 | — | `PREPAREE` | Sélection d'un devis | Numéro `BC-AAAA-NNNN`, lignes recopiées, total calculé |
| C2 | `PREPAREE` | `ENVOYEE` | Action « envoyer au fournisseur » | `envoyee_at` |
| C3 | `PREPAREE`/`ENVOYEE` | `ANNULEE` | Action « annuler » | Impossible dès la première réception |
| C4 | `ENVOYEE` | `CONFIRMEE` | Accusé du fournisseur | — |
| C5 | `CONFIRMEE`/`ENVOYEE` | `LIVREE_PARTIELLEMENT` | Réception dont le cumul < commandé | Calculé, non saisi |
| C6 | `LIVREE_PARTIELLEMENT` | `LIVREE` | Cumul reçu = commandé | `livree_at` |
| C7 | `LIVREE` | `CLOTUREE` | Clôture manuelle après affectations | `cloturee_at` |

Le statut de commande n'est **jamais** saisi à la main au-delà de `CONFIRMEE` : il découle des réceptions.

## 3.6 Réception : calcul du restant

Pour chaque ligne de commande :

```
quantite_recue  = Σ reception_details.quantite_recue (réceptions non annulées)
quantite_restante = commande_details.quantite - quantite_recue
```

- `quantite_recue` ne peut jamais dépasser `commande_details.quantite` → erreur `RECEPTION_EXCEDENTAIRE` (422) avec la quantité maximale acceptable.
- Quand toutes les lignes ont `quantite_restante = 0`, la commande passe automatiquement en `LIVREE`.
- Une réception peut porter sur un sous-ensemble de lignes (livraison partielle en nature).

## 3.7 Affectation

| État | Sens | Transitions |
| --- | --- | --- |
| `ACTIVE` | Bien détenu par un utilisateur/service | → `REVOQUEE` (retour au magasin) ; → `RETOURNEE` (restitution) |
| `REVOQUEE` | Affectation annulée, bien disponible | → nouvelle affectation `ACTIVE` |
| `RETOURNEE` | Bien restitué et clôturé | Final |

Règles :
- Un bien durable réceptionné peut être affecté **au plus** à hauteur de la quantité reçue (une ligne de 5 portables → 5 affectations possibles, une par bien physique).
- `numero_inventaire` unique parmi les affectations `ACTIVE` (index partiel).
- Un bien `ENDOMMAGE` ou `DEFECTUEUX` peut être affecté mais signalé visuellement ; il ne peut pas être clôturé sans commentaire.

## 3.8 Notifications déclenchées

| Événement | Destinataire | Type | Canal v1 |
| --- | --- | --- | --- |
| Demande soumise | Validateurs du niveau 1 | `DEMANDE_A_VALIDER` | In-app |
| Demande approuvée (niveau intermédiaire) | Validateurs du niveau suivant | `DEMANDE_A_VALIDER` | In-app |
| Demande validée | Gestionnaire achats + demandeur | `DEMANDE_VALIDEE` | In-app |
| Demande rejetée | Demandeur | `DEMANDE_REJETEE` | In-app |
| Devis retenu | Gestionnaire (confirmation) | `DEVIS_RETENU` | In-app |
| Commande créée / envoyée | Gestionnaire, demandeur | `COMMANDE_CREEE` | In-app |
| Réception enregistrée | Demandeur, gestionnaire | `RECEPTION_ENREGISTREE` | In-app |
| Date de livraison dépassée | Gestionnaire | `LIVRAISON_EN_RETARD` | In-app (P2) |

Les notifications ne sont **jamais** un canal de décision : l'état fait foi en base.
