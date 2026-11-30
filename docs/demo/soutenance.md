# Scénario de soutenance — 10 minutes

Objectif : démontrer la chaîne complète **besoin → validation → devis → commande → réception → inventaire**, avec la traçabilité et les garde-fous.

## Avant de commencer (2 min, hors chrono)

```bash
podman start projet-gest-db                     # PostgreSQL 16
cd backend && java -jar target/projet_gest-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
cd frontend && npm run start                    # http://localhost:3000
```

Comptes (mot de passe de démonstration : `Demo@2026x`, admin : `Admin@2026`) :

| Rôle | Compte | Usage dans la démo |
| --- | --- | --- |
| Demandeur | `demandeur@example.mg` | crée et soumet |
| Responsable | `responsable@example.mg` | approuve |
| Gestionnaire | `gestionnaire@example.mg` | devis, commande, réception, affectation |
| Administrateur | `admin@example.mg` | comptes, journal d'audit |

État de départ : `DA-2026-00032` (validée, sans devis), `DA-2026-00004` (devis reçus, un devis au-dessus du budget), `BC-2026-0001` (livrée, 5 ordinateurs), 4 biens au parc dont un révoqué.

## Déroulé chronométré

**0:00 — Tableau de bord (gestionnaire)**
Montrer les 8 indicateurs, la courbe 6 mois, les achats par catégorie, les raccourcis « à traiter ». Filtre agence : « le périmètre du rôle s'applique à chaque indicateur ».

**1:00 — Demande (demandeur)**
`Demandes → Nouvelle demande` : objet « Vidéoprojecteurs salle de réunion », budget 1 800 000, deux lignes. `Enregistrer et soumettre`.
Insister : numéro `DA-2026-…` généré à la soumission, pas avant (un brouillon n'immobilise pas de numéro).

**2:30 — Validation (responsable)**
`Validations` : la demande apparaît dans la file, badge « Niveau 1 ». `Approuver` avec commentaire. La timeline se met à jour, l'audit enregistre acteur + horodatage. Rappeler la séparation des tâches : un validateur ne peut pas valider sa propre demande (`422 SELF_VALIDATION`).

**4:00 — Devis et sélection (gestionnaire)**
Ouvrir la demande validée, `Ajouter un devis` : Société A 1 750 000 / 10 jours, puis Société B 1 900 000 / 5 jours. Montrer la comparaison (écart au meilleur prix, écart de délai, conformité budget). `Retenir` le devis A → commande `BC-2026-…` créée automatiquement, autres devis écartés.

**6:00 — Commande (gestionnaire)**
`Commandes` → la nouvelle commande. `Bon de commande (PDF)` : téléchargement réel. `Envoyer au fournisseur` puis `Marquer confirmée`.

**7:00 — Réception partielle (gestionnaire)**
`Réceptionner` : saisir 1 sur 2. La commande passe `Livrée partiellement`, avancement 50 %. Retenter 5 sur 2 → refus `RECEPTION_EXCEDENTAIRE` avec le maximum autorisé. Terminer la réception → `Livrée`, demande `Réceptionnée`, procès-verbal PDF téléchargeable.

**8:30 — Inventaire et parc (gestionnaire)**
`Parc → Affecter un bien` : choisir la ligne reçue, détenteur, état. Numéro `INFO-2026-…` proposé. Ouvrir la fiche : cycle de vie complet (demande → commande → réception → affectations). Révoquer avec motif.

**9:30 — Recherche et audit (gestionnaire puis admin)**
Barre supérieure : `INFO-2026` → résultats rapides. Puis `Administration → Journal d'audit` (admin) : filtrer `SUBMIT` ou `RECEPTION_CREATE`, montrer acteur, transition et payload.

## Questions probables et réponses courtes

- **Pourquoi un seul devis retenu ?** Index unique partiel en base + garde service : deux devis retenus sont impossibles, même en concurrence.
- **Et si deux gestionnaires réceptionnent en même temps ?** `PESSIMISTIC_WRITE` sur la commande : le second attend, puis voit le restant à jour.
- **Les montants sont-ils fiables ?** `BigDecimal` de bout en bout, répartition au centime sur les lignes (somme exacte = montant du devis), aucun calcul monétaire côté client.
- **Que se passe-t-il si le budget est dépassé ?** `422 BUDGET_EXCEEDED` sauf justification saisie dans le commentaire du devis.
- **Preuves de qualité ?** 21 tests backend, 1 scénario E2E Playwright, mesure p95 < 400 ms sur 50 000 demandes (`docs/specs/13-recette.md`).

## En cas d'incident

- Base arrêtée : `podman start projet-gest-db`.
- Port occupé : `SERVER_PORT=8081` pour l'API, `NEXT_PUBLIC_API_URL` aligné côté front.
- Données polluées pendant les essais : `docs/specs/13-recette.md §13.4` décrit le nettoyage des lignes `PERF-%` ; supprimer les demandes de test par leur objet (`E2E %`, `Test %`).
