# 00 — Brief source (reconstitution)

Reconstitution du cahier des charges fourni sous forme de 33 captures d'écran (`../specs/Messenger_creation_*.jpeg`). Le texte est fidèle ; les rares zones coupées entre deux captures sont signalées par `[…]` et reprises dans le document 10.

Le document original est structuré en 22 sections, précédées d'un message d'accompagnement.

---

## Message d'accompagnement

> Bonjour,
>
> Dans le cadre du stage en L3 à l'ENI, nous proposons le thème suivant :
>
> **« Conception et développement d'une application web de gestion et de suivi des achats et acquisitions de biens »**

## 1. Contexte

La gestion des achats nécessite le suivi de plusieurs étapes, depuis l'expression du besoin jusqu'à la réception et l'affectation du matériel.

Les demandes peuvent concerner notamment :

- le matériel informatique ;
- le mobilier de bureau ;
- les fournitures ;
- les équipements techniques ;
- les autres biens nécessaires au fonctionnement des services.

L'objectif du projet est de développer une application web permettant de centraliser, suivre et tracer l'ensemble du processus d'achat et d'acquisition.

## 2. Objectif général

Mettre en place une application permettant de gérer le cycle complet d'une demande d'achat :

```
Expression du besoin → Validation → Consultation → Devis → Commande
→ Réception → Affectation → Archivage
```

## 3. Objectifs spécifiques

L'application devra permettre de :

- enregistrer les demandes d'achat ;
- identifier le demandeur et son service ;
- définir la catégorie du bien demandé ;
- enregistrer les quantités et caractéristiques ;
- suivre le budget prévu ;
- gérer les fournisseurs ;
- enregistrer les devis ;
- comparer plusieurs offres ;
- suivre les validations ;
- enregistrer les commandes ;
- enregistrer les réceptions ;
- gérer les livraisons partielles ou complètes ;
- affecter les biens aux utilisateurs ou services ;
- conserver l'historique des opérations ;
- générer des statistiques et tableaux de bord ;
- produire des rapports.

## 4. Catégories de biens

Le système devra permettre de gérer différentes catégories.

**Matériel informatique :** ordinateur ; ordinateur portable ; écran ; imprimante ; scanner ; serveur ; disque SSD/HDD ; onduleur ; switch ; routeur ; accessoires informatiques.

**Mobilier :** bureau ; chaise ; fauteuil ; armoire ; table de réunion ; étagère ; meuble de rangement.

**Fournitures et consommables :** papier ; cartouches ; toners ; fournitures de bureau ; câbles ; accessoires divers.

**Autres équipements :** équipements électriques ; équipements de sécurité ; équipements techniques ; autres biens nécessaires aux services.

## 5. Gestion des demandes d'achat

Un utilisateur pourra créer une demande comprenant :

- numéro de demande ;
- date ;
- demandeur ;
- service ;
- agence ;
- catégorie ;
- article ;
- quantité ;
- description ;
- justification du besoin ;
- budget estimatif ;
- niveau de priorité ;
- pièce jointe éventuelle.

Exemple :

> DA-2026-00125
> Demande : 5 ordinateurs portables
> Service : Informatique
> Budget estimatif : 12 500 000 Ar
> Justification : renouvellement des postes obsolètes
> Priorité : Normale

## 6. Workflow de validation

Le système devra gérer un workflow configurable.

```
Brouillon
   ↓
Soumise
   ↓
En attente de validation
   ↓
Validée / Rejetée
   ↓
Consultation fournisseurs
   ↓
Devis reçus
   ↓
Choix du fournisseur
   ↓
Commande
   ↓
Réception
   ↓
Affectation
   ↓
Clôturée
```

Chaque changement de statut devra être enregistré dans l'historique.

## 7. Gestion des fournisseurs

L'application devra permettre d'enregistrer :

- raison sociale ;
- adresse ;
- téléphone ;
- email ;
- personne de contact ;
- numéro d'identification éventuel ;
- catégories de produits proposées ;
- historique des achats.

## 8. Gestion des devis

Pour chaque demande, plusieurs fournisseurs pourront être associés.

Exemple :

| Fournisseur | Montant | Délai | Statut |
| --- | --- | --- | --- |
| Fournisseur A | 10 500 000 Ar | 15 jours | Reçu |
| Fournisseur B | 11 200 000 Ar | 10 jours | Reçu |
| Fournisseur C | 10 900 000 Ar | 20 jours | Reçu |

L'application devra permettre d'enregistrer les devis et de conserver les documents associés.

## 9. Gestion des commandes

Après validation du fournisseur, l'utilisateur pourra créer une commande comprenant :

- numéro de commande ;
- fournisseur ;
- date ;
- demande associée ;
- articles ;
- quantités ;
- prix unitaires ;
- montant total ;
- délai prévu ;
- statut de commande.

Statuts possibles :

```
Préparée → Envoyée → Confirmée → Livrée partiellement → Livrée → Clôturée
```

## 10. Gestion des réceptions

Lors de la réception, l'utilisateur devra pouvoir enregistrer :

- date de réception ;
- numéro de commande ;
- quantité commandée ;
- quantité reçue ;
- quantité restante ;
- état des biens ;
- observations ;
- bon de livraison ;
- pièces justificatives.

Le système devra permettre de gérer une réception partielle.

Exemple :

> Commande : 10 chaises
> Première livraison : 6
> Deuxième livraison : 4
> → Commande automatiquement considérée comme complète après réception des 10.

## 11. Gestion de l'affectation

Pour les biens nécessitant une affectation, le système devra enregistrer :

- bien ;
- numéro d'inventaire ;
- utilisateur ;
- service ;
- agence ;
- date d'affectation ;
- responsable ;
- état du bien.

Exemple :

> PC portable Lenovo
> N° inventaire : INFO-2026-015
> Affecté à : Utilisateur X
> Service : Finance
> Agence : Tôlagnaro

Cette fonctionnalité permettra ensuite de faire le lien avec la gestion du parc informatique et du mobilier.

## 12. Gestion des documents

L'application pourra permettre de joindre :

- demande d'achat ;
- devis ;
- bon de commande ;
- facture ;
- bon de livraison ;
- procès-verbal de réception ;
- autres justificatifs.

Les documents devront être associés à la demande concernée.

## 13. Tableau de bord

Le tableau de bord devra présenter notamment :

- nombre de demandes ;
- demandes en attente ;
- demandes validées ;
- demandes rejetées ;
- commandes en cours ;
- commandes livrées ;
- réceptions en attente ;
- montant total des achats ;
- achats par catégorie ;
- achats par agence ;
- achats par période ;
- achats par fournisseur.

Exemple — Achats du mois :

| Catégorie | Montant |
| --- | --- |
| Informatique | 15 000 000 Ar |
| Mobilier | 8 500 000 Ar |
| Fournitures | 3 200 000 Ar |
| Autres équipements | 4 000 000 Ar |

## 14. Recherche et filtres

L'utilisateur devra pouvoir rechercher par :

- numéro de demande ;
- demandeur ;
- agence ;
- service ;
- fournisseur ;
- catégorie ;
- période ;
- statut ;
- montant.

## 15. Gestion des utilisateurs et droits

Les rôles pourront être :

**Administrateur**

- paramétrage complet ;
- gestion utilisateurs ;
- accès à toutes les données.

**Demandeur**

- création et suivi de ses demandes.

**Responsable**

- validation ou rejet des demandes.

[… la suite de la liste des rôles n'apparaît sur aucune capture — voir hypothèse A-03]

## 16. Historique des opérations

[… intitulé de section non capturé ; la capture montre un exemple de journal :]

| Date | Acteur (rôle) | Action |
| --- | --- | --- |
| 30/09/2026 | Achats | Ajout devis |
| 01/10/2026 | Achats | Commande |
| 15/10/2026 | Gestionnaire | Réception |

## 17. Base de données

Les principales tables pourront être :

- `users`
- `roles`
- `agences`
- `validations`
- `devis`
- `commandes`
- `commande_details`
- `receptions`
- `reception_details`
- `affectations`
- `documents`
- `historique`
- `notifications`

[… fin de la liste non capturée — voir doc 04 pour les tables complémentaires]

## 18. Technologies proposées

**Frontend :** HTML5 ; CSS3 ; Bootstrap ; JavaScript ou React.js.

**Backend :** Laravel/PHP, Spring Boot/Java, Node.js ou Django/Python.

**Base de données :** MySQL ou PostgreSQL.

**Outils :** Git ; GitHub/GitLab ; Postman ; Draw.io ; UML.

## 19. Fonctionnalités obligatoires

Pour respecter le niveau L3, les fonctionnalités prioritaires seront :

1. Authentification ;
2. Gestion des utilisateurs ;
3. Gestion des articles et catégories ;
4. Gestion des fournisseurs ;
5. Création des demandes ;
6. Validation ;
7. Gestion des devis ;
8. Gestion des commandes ;
9. Gestion des réceptions ;
10. Affectation des biens ;
11. Historique ;
12. Tableau de bord.

## 20. Fonctionnalités avancées

En fonction du temps disponible, pourront être développées :

- notifications par email ;
- génération automatique de PDF ;
- export Excel ;
- QR Code des biens ;
- signature électronique ;
- comparaison automatique des devis ;
- système de notifications d'échéances ;
- application mobile ;
- API REST.

## 21. Livrables

[… intitulé de section non capturé]

- présentation PowerPoint ;
- démonstration de l'application.

## 22. Résultat attendu

L'application devra permettre de suivre une acquisition depuis la demande initiale jusqu'à la réception et l'affectation du bien, avec une traçabilité complète.

Le projet devra notamment permettre de répondre rapidement aux questions suivantes :

- Qui a demandé le bien ?
- Qu'a-t-il demandé ?
- Pour quel service / agence ?
- Quel fournisseur a été retenu ?
- Quel est le montant ?
- La commande a-t-elle été livrée ?
- Quelle quantité a été reçue ?
- À qui le bien a-t-il été affecté ?
- Quel est l'historique de l'opération ?

---

## Annexe — Correspondance sections ↔ captures

Les captures ont été prises dans un ordre d'enregistrement qui n'est pas l'ordre du document ; l'ordre de lecture a été reconstitué par le contenu.

| Section | Captures |
| --- | --- |
| Message d'accueil + 1. Contexte (début) | `51C81E1B…`, `6CD269EF…` |
| 1 (fin) + 2. Objectif général | `31C31237…` |
| 3. Objectifs spécifiques | `654926BE…`, `A5DF911A…` |
| 4. Catégories de biens | `A5DF911A…`, `F7C36E4C…`, `8A0B5665…`, `CC167979…` |
| 5. Gestion des demandes d'achat | `CC167979…`, `35295D4E…`, `4228AAC4…` |
| 6. Workflow de validation | `A59337A3…`, `288EEBEE…`, `5C553741…` |
| 7. Gestion des fournisseurs | `5C553741…`, `A8E8CF33…` |
| 8. Gestion des devis | `A8E8CF33…`, `1D8C1DB1…` |
| 9. Gestion des commandes | `1D8C1DB1…`, `9125BAAF…`, `A375C7CD…` |
| 10. Gestion des réceptions | `A375C7CD…`, `952766CB…` |
| 11. Gestion de l'affectation | `952766CB…`, `542DD87B…`, `8851815C…` |
| 12. Gestion des documents | `8851815C…`, `E33FFF6B…` |
| 13. Tableau de bord | `E33FFF6B…`, `62987738…`, `BEF57D4B…` |
| 14. Recherche et filtres | `BEF57D4B…`, `AD181F0A…` |
| 15. Utilisateurs et droits | `AD181F0A…`, `E1FCD6FB…` |
| 16. Historique | `945581AB…` |
| 17. Base de données | `945581AB…`, `5165CF79…` |
| 18. Technologies | `9DFD3A02…`, `02BD4134…` |
| 19. Fonctionnalités obligatoires | `6B9D76D0…`, `C2DBC31D…` |
| 20. Fonctionnalités avancées | `C2DBC31D…` |
| 21. Livrables + 22. Résultat attendu | `4D3A043C…`, `402913B2…` |

Total : 33 fichiers, tous exploités.
