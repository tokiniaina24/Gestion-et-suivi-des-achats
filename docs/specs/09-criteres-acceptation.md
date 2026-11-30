# 09 — Critères d'acceptation (Gherkin)

Ces scénarios sont la référence des tests d'intégration (backend) et E2E (Playwright). Un scénario accepté = au moins un test automatisé qui l'exécute.

Convention : les scénarios utilisent les données du brief (Ariary, agence de Tôlagnaro, 5 portables à 12 500 000 Ar).

---

## 9.1 Authentification

```gherkin
Fonctionnalité: Authentification

  Scénario: Connexion réussie
    Étant donné un utilisateur actif "toky@example.mg" de rôle "DEMANDEUR"
    Quand il saisit son email et son mot de passe corrects
    Alors l'API renvoie 200 avec un access token valable 15 minutes
    Et un cookie "refresh_token" HttpOnly est posé
    Et la réponse contient ses rôles, son agence et son service

  Scénario: Mot de passe incorrect
    Étant donné un utilisateur actif
    Quand il saisit un mot de passe erroné
    Alors l'API renvoie 401 "AUTHENTICATION_FAILED"
    Et le message affiché est « Identifiants invalides »
    Et le compteur d'échecs de l'utilisateur est incrémenté

  Scénario: Verrouillage après cinq échecs
    Étant donné un utilisateur ayant échoué 5 fois de suite
    Quand il saisit le bon mot de passe
    Alors l'API renvoie 401 et le compte reste verrouillé 15 minutes
    Et aucune indication ne révèle que le compte existe

  Scénario: Compte désactivé
    Étant donné un utilisateur dont le compte est désactivé
    Quand il tente de se connecter
    Alors l'API renvoie 401 "AUTHENTICATION_FAILED"

  Scénario: Accès à une page protégée sans session
    Étant donné un navigateur sans cookie de session
    Quand il ouvre "/demandes"
    Alors il est redirigé vers "/login?next=/demandes"

  Scénario: Expiration de l'access token
    Étant donné une session dont l'access token a expiré
    Quand l'application appelle une API protégée
    Alors le client tente un rafraîchissement une seule fois
    Et rejoue la requête initiale sans que l'utilisateur ne voie d'erreur
```

## 9.2 Demandes d'achat

```gherkin
Fonctionnalité: Création d'une demande d'achat

  Contexte:
    Étant donné un utilisateur "Toky" de rôle "DEMANDEUR", service "Informatique", agence "Tôlagnaro"

  Scénario: Enregistrement d'un brouillon
    Quand il crée une demande avec l'objet "5 ordinateurs portables"
      Et une ligne "Ordinateur portable", quantité 5, prix estimé 2 500 000 Ar
      Et une justification de 60 caractères
      Et un budget estimatif de 12 500 000 Ar
    Alors la demande est créée au statut "BROUILLON"
    Et aucune demande ne porte de numéro
    Et le total des lignes vaut 12 500 000 Ar

  Scénario: Justification trop courte
    Quand il soumet un brouillon dont la justification fait 10 caractères
    Alors l'API renvoie 400 "VALIDATION_ERROR"
    Et l'erreur cible le champ "justification"

  Scénario: Budget inférieur à la somme des lignes
    Quand il saisit un budget de 10 000 000 Ar et des lignes pour 12 500 000 Ar
    Alors l'API revoie 422 "BUDGET_EXCEEDED"
    Et le message indique le montant minimal attendu

  Scénario: Soumission et attribution du numéro
    Étant donné un brouillon valide
    Quand il le soumet le 1er octobre 2026
    Alors le statut devient "EN_ATTENTE_VALIDATION"
    Et le numéro "DA-2026-00125" est attribué
    Et une validation de niveau 1 est créée au statut "EN_ATTENTE"
    Et une entrée "SUBMIT" apparaît dans l'historique
    Et le brouillon n'est plus modifiable

  Scénario: Numérotation sans trou après échec
    Étant donné deux brouillons soumis dans la même seconde
    Quand la première soumission échoue (erreur serveur)
    Alors seule la seconde consomme un numéro
    Et la séquence reste continue

  Scénario: Un demandeur ne voit que ses demandes
    Étant donné une demande créée par un autre demandeur de la même agence
    Quand "Toky" liste les demandes
    Alors cette demande n'apparaît pas
    Et un appel direct à son détail renvoie 404
```

## 9.3 Validation

```gherkin
Fonctionnalité: Validation des demandes

  Scénario: Approbation à un seul niveau (montant sous le seuil)
    Étant donné une demande de 3 000 000 Ar en attente de validation
    Et un seuil de deux niveaux fixé à 5 000 000 Ar
    Quand le responsable approuve sans commentaire
    Alors la demande passe à "VALIDEE"
    Et le demandeur et le gestionnaire reçoivent une notification
    Et l'historique contient "APPROVE" avec le statut avant et après

  Scénario: Deux niveaux au-delà du seuil
    Étant donné une demande de 12 500 000 Ar
    Quand le responsable de niveau 1 approuve
    Alors la demande reste "EN_ATTENTE_VALIDATION"
    Et une validation de niveau 2 est créée pour le second validateur
    Quand le validateur de niveau 2 approuve
    Alors la demande passe à "VALIDEE"

  Scénario: Rejet motivé
    Étant donné une demande en attente
    Quand le responsable rejette avec le commentaire "Budget insuffisant ce trimestre"
    Alors la demande passe à "REJETEE"
    Et le motif est enregistré et visible par le demandeur
    Et la demande ne peut plus être validée

  Scénario: Rejet sans motif
    Quand le responsable rejette sans commentaire
    Alors l'API renvoie 400 "VALIDATION_ERROR" sur le champ "comment"

  Scénario: Auto-validation interdite
    Étant donné un utilisateur cumulant "DEMANDEUR" et "RESPONSABLE"
    Et une demande dont il est l'auteur
    Quand il tente de l'approuver
    Alors l'API renvoie 422 "SELF_VALIDATION"

  Scénario: Responsable hors périmètre
    Étant donné une demande de l'agence "Tôlagnaro"
    Et un responsable rattaché à l'agence "Antananarivo"
    Quand il tente d'approuver cette demande
    Alors l'API renvoie 404 (la ressource est hors périmètre)
```

## 9.4 Devis

```gherkin
Fonctionnalité: Devis fournisseurs

  Scénario: Trois devis comparés
    Étant donné une demande validée de 5 portables
    Quand le gestionnaire saisit les devis A (10 500 000 Ar, 15 j), B (11 200 000 Ar, 10 j) et C (10 900 000 Ar, 20 j)
    Alors la demande passe à "DEVIS_RECUS"
    Et l'écran de comparaison désigne A comme moins-disant et B comme plus rapide
    Et chaque devis indique son écart au meilleur prix et au meilleur délai

  Scénario: Doublon fournisseur refusé
    Étant donné un devis existant du fournisseur A pour cette demande
    Quand le gestionnaire ajoute un second devis du fournisseur A
    Alors l'API renvoie 409 "DUPLICATE_QUOTE"

  Scénario: Sélection du devis
    Quand le gestionnaire retient le devis A
    Alors A passe au statut "RETENU", B et C à "ECARTE"
    Et la demande passe à "FOURNISSEUR_RETENU"
    Et une commande "PREPAREE" est créée avec un numéro "BC-2026-0012"
    Et le montant total de la commande vaut 10 500 000 Ar

  Scénario: Devis au-delà du budget
    Étant donné un budget estimatif de 10 000 000 Ar
    Quand le gestionnaire retient un devis de 11 200 000 Ar sans justification
    Alors l'API renvoie 422 "BUDGET_EXCEEDED"
    Quand il saisit la justification "Délai impératif de 10 jours"
    Alors la sélection est acceptée et la justification est journalisée

  Scénario: Commande impossible sans devis
    Étant donné une demande validée sans aucun devis
    Quand le gestionnaire tente de créer une commande
    Alors l'API renvoie 409 "INVALID_STATE_TRANSITION"
```

## 9.5 Commandes

```gherkin
Fonctionnalité: Cycle de vie d'une commande

  Scénario: Total calculé serveur
    Étant donné une commande de 10 chaises à 1 050 000 Ar l'unité
    Quand le client envoie un total de 9 000 000 Ar
    Alors la commande est enregistrée avec un total de 10 500 000 Ar

  Scénario: Envoi puis confirmation
    Quand le gestionnaire envoie la commande
    Alors le statut devient "ENVOYEE" et la date d'envoi est renseignée
    Quand le fournisseur confirme et que le gestionnaire l'enregistre
    Alors le statut devient "CONFIRMEE"

  Scénario: Annulation impossible après réception
    Étant donné une commande ayant reçu une livraison partielle
    Quand le gestionnaire tente de l'annuler
    Alors l'API renvoie 409 "INVALID_STATE_TRANSITION"
```

## 9.6 Réceptions (exemple du brief §10)

```gherkin
Fonctionnalité: Réception partielle

  Contexte:
    Étant donné une commande "BC-2026-0012" de 10 chaises au statut "CONFIRMEE"

  Scénario: Première livraison de 6 chaises
    Quand le gestionnaire enregistre une réception de 6 chaises le 15/10/2026
    Alors un numéro "BR-2026-0007" est attribué
    Et la ligne indique commandé 10, reçu 6, restant 4
    Et la commande passe à "LIVREE_PARTIELLEMENT"
    Et la demande associée passe à "RECEPTIONNEE"

  Scénario: Deuxième livraison de 4 chaises
    Étant donné la réception précédente de 6 chaises
    Quand le gestionnaire enregistre 4 chaises
    Alors le restant passe à 0
    Et la commande passe automatiquement à "LIVREE"
    Et aucune action manuelle n'est nécessaire

  Scénario: Réception excédentaire refusée
    Étant donné 4 chaises restantes
    Quand le gestionnaire saisit 6 chaises
    Alors l'API renvoie 422 "RECEPTION_EXCEDENTAIRE"
    Et le message indique « maximum 4 »
    Et aucune réception n'est enregistrée

  Scénario: Réception de deux commandes en parallèle
    Étant donné la même commande ouverte dans deux onglets
    Quand les deux onglets valident 4 chaises simultanément
    Alors une seule réception est acceptée
    Et la seconde reçoit 422 avec le restant réel (0)

  Scénario: État du bien dégradé
    Quand le gestionnaire réceptionne 2 chaises avec l'état "ENDOMMAGE"
    Alors la réception est acceptée
    Et les biens sont visuellement signalés dans le parc
```

## 9.7 Affectations

```gherkin
Fonctionnalité: Affectation des biens

  Scénario: Affectation d'un portable réceptionné
    Étant donné une ligne de commande de 5 portables entièrement reçue
    Quand le gestionnaire affecte un bien "PC portable Lenovo" à "Utilisateur X", service "Finance", agence "Tôlagnaro"
    Alors un numéro "INFO-2026-015" est proposé et accepté
    Et l'affectation est au statut "ACTIVE"
    Et la fiche du bien présente la chaîne demande → commande → réception → affectation

  Scénario: Numéro d'inventaire déjà utilisé
    Étant donné une affectation active portant "INFO-2026-015"
    Quand le gestionnaire saisit à nouveau ce numéro
    Alors l'API renvoie 409 "CONFLICT"

  Scénario: Affectation au-delà de la quantité reçue
    Étant donné 3 portables reçus
    Quand le gestionnaire crée une quatrième affectation pour cette ligne
    Alors l'API renvoie 422 avec le nombre maximal d'affectations possibles

  Scénario: Révocation
    Quand le gestionnaire révoque l'affectation avec le motif "Mutation"
    Alors le statut devient "REVOQUEE"
    Et le bien redevient affectable
    Et l'historique conserve l'affectation d'origine
```

## 9.8 Documents

```gherkin
Fonctionnalité: Pièces jointes

  Scénario: Dépôt d'un devis PDF
    Quand le gestionnaire téléverse "devis-A.pdf" (1,2 Mo) sur un devis
    Alors le document est associé au devis avec le type "DEVIS"
    Et le nom d'origine est conservé en métadonnée
    Et la clé de stockage ne contient pas le nom fourni par l'utilisateur

  Scénario: Type de fichier refusé
    Quand il téléverse "script.exe"
    Alors l'API renvoie 415 "UNSUPPORTED_FILE_TYPE"

  Scénario: Fichier trop volumineux
    Quand il téléverse un fichier de 15 Mo
    Alors l'API renvoie 413 "FILE_TOO_LARGE"

  Scénario: Téléchargement hors périmètre
    Étant donné un document rattaché à une demande d'une autre agence
    Quand un demandeur tente de le télécharger
    Alors l'API renvoie 404
```

## 9.9 Tableau de bord

```gherkin
Fonctionnalité: Indicateurs

  Scénario: Achats du mois conformes au brief §13
    Étant donné en octobre 2026 : 15 000 000 Ar informatique, 8 500 000 Ar mobilier, 3 200 000 Ar fournitures, 4 000 000 Ar autres
    Quand le gestionnaire ouvre le tableau de bord sur octobre 2026
    Alors le montant total des achats affiche 30 700 000 Ar
    Et la répartition par catégorie reprend les quatre montants
    Et le total des catégories égale le total affiché

  Scénario: Périmètre respecté
    Étant donné un responsable rattaché à l'agence de Tôlagnaro
    Quand il ouvre le tableau de bord
    Alors seules les demandes et commandes de son agence sont comptées

  Scénario: Filtre de période
    Quand l'utilisateur choisit "septembre 2026"
    Alors les indicateurs ne portent que sur septembre
    Et les graphiques se réactualisent sans rechargement de page
```

## 9.10 Traçabilité (question du brief §22)

```gherkin
Fonctionnalité: Répondre aux questions du brief

  Scénario: Fiche de synthèse d'une acquisition
    Étant donné une demande clôturée
    Quand un auditeur ouvre sa fiche
    Alors il lit en un écran : qui a demandé, quoi, pour quel service et quelle agence,
      quel fournisseur a été retenu, pour quel montant, si la commande a été livrée,
      quelle quantité a été reçue, à qui le bien a été affecté et l'historique complet

  Scénario: Historique immuable
    Quand un administrateur tente de modifier ou supprimer une entrée d'historique
    Alors aucune API ne le permet
    Et une requête directe en base est le seul moyen (hors application)
```

---

## 9.11 Correspondance scénarios ↔ tests

| Scénario | Test automatisé | Niveau |
| --- | --- | --- |
| Connexion, échec, verrouillage | `AuthIT` | Intégration |
| Expiration + refresh | `TokenRefreshIT` | Intégration |
| Création brouillon, règles de validation | `RequestServiceTest` | Unitaire |
| Numérotation sans trou | `NumberingServiceTest` | Unitaire |
| Périmètre demandeur/responsable | `ScopeGuardTest` + `RequestApiIT` | Intégration |
| Approbation 1 et 2 niveaux | `ApprovalWorkflowTest` | Intégration |
| Auto-validation refusée | `ApprovalWorkflowTest` | Intégration |
| Comparaison de devis | `QuoteComparisonTest` | Unitaire |
| Doublon de devis | `QuoteApiIT` | Intégration |
| Total de commande recalculé | `OrderServiceTest` | Unitaire |
| Réception 6 + 4 → LIVREE | `ReceptionWorkflowIT` | Intégration |
| Réception excédentaire | `ReceptionServiceTest` | Unitaire |
| Concurrence sur réception | `ReceptionConcurrencyIT` | Intégration |
| Numéro d'inventaire unique | `AssignmentApiIT` | Intégration |
| Upload refusé / trop gros | `DocumentApiIT` | Intégration |
| Tableau de bord conforme au brief | `DashboardApiIT` | Intégration |
| Parcours complet DA → parc | `e2e/purchase-flow.spec.ts` | Playwright |
| Garde de routes et redirections | `e2e/auth.spec.ts` | Playwright |
