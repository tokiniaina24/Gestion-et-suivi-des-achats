# 10 — Décisions ouvertes, hypothèses et points à confirmer

Ce document liste ce qui **n'est pas** déterminé par les captures, l'hypothèse retenue pour pouvoir avancer, et l'impact d'un désaccord. À valider avec le porteur du projet (encadrant ou client) avant la fin du sprint S1.

## 10.1 Zones coupées dans les captures

| # | Section | Ce qui manque | Hypothèse retenue |
| --- | --- | --- | --- |
| A-01 | §15 Utilisateurs et droits | La liste des rôles s'arrête après « Responsable » | Ajout de `GESTIONNAIRE` (achats) et `AUDITEUR` (lecture seule). Le brief cite pourtant un « Gestionnaire » dans l'exemple d'historique (§16) : le rôle existe donc bien. |
| A-02 | §17 Base de données | La liste des tables s'arrête à `notifications` | Ajout de `services`, `categories`, `items`, `suppliers`, `supplier_categories`, `purchase_requests`, `purchase_request_lines`, `number_sequences`, `refresh_tokens`, `workflow_rules`, `settings` — nécessaires aux fonctionnalités décrites. |
| A-03 | §16 Historique | L'intitulé de la section n'apparaît pas | Section comprise comme « journal des opérations », modélisée par `audit_log` + timeline par entité. |
| A-04 | §21 Livrables | L'intitulé n'apparaît pas | Compris comme « livrables de fin de stage » : code, base, documentation, PowerPoint, démonstration. |
| A-05 | §5 Demandes | Une seule ligne d'article est décrite | Modélisation multi-lignes (une demande peut contenir plusieurs articles), ce qui est le cas réel d'une demande de service. L'exemple du brief reste valide avec une seule ligne. |

## 10.2 Questions à trancher

| # | Question | Options | Recommandation | Impact si refusée |
| --- | --- | --- | --- | --- |
| Q-01 | Qui saisit les devis : le gestionnaire achats ou chaque fournisseur via un portail ? | (a) gestionnaire (b) portail fournisseur | **(a)** — un portail est un projet à part entière | Aucun code à jeter : le portail consommerait la même API |
| Q-02 | Le budget est-il un simple estimatif ou un contrôle bloquant sur une enveloppe par service ? | (a) informatif (b) enveloppe consommable | **(a)** en v1, avec alerte | (b) ajoute un module budget (≈ 5 j) non prévu |
| Q-03 | Combien de niveaux de validation au maximum ? | 1, 2 ou 3 | **2 par défaut**, paramétrable 1 à 3 | 3 niveaux déjà supportés par la table `workflow_rules` |
| Q-04 | Un bien peut-il être affecté à un service sans utilisateur nommé (bien de service) ? | oui / non | **Oui** (détenteur facultatif) | Sinon, les biens collectifs (imprimante partagée) n'ont pas de place |
| Q-05 | Les fournitures (papier, toner) passent-elles par la réception puis la clôture, sans affectation ? | oui / non | **Oui** (FR-F8) | Sinon, création artificielle d'affectations de consommables |
| Q-06 | Faut-il gérer plusieurs devises ? | non / oui | **Non** (MGA uniquement) | Multi-devises = taux de change, refonte du modèle monétaire |
| Q-07 | Les documents doivent-ils rester accessibles après clôture de la demande ? | oui / non | **Oui**, en lecture seule | Archivage externe nécessaire sinon |
| Q-08 | Un demandeur peut-il rattacher sa demande à une autre agence que la sienne ? | oui / non | **Oui**, avec contrôle du rôle (le gestionnaire et l'admin peuvent) | Sinon, un service central ne peut pas commander pour une agence |
| Q-09 | Les notifications email sont-elles attendues pour la soutenance ? | oui / non | **Non** en v1, port prêt (P2) | Ajouter 1,5 j + configuration SMTP |
| Q-10 | Hébergement de la démonstration : local ou serveur ? | local / VPS | **Local** avec `docker compose` | Un VPS impose TLS, reverse proxy, sauvegardes |

## 10.3 Décisions déjà prises (à ne pas rouvrir sans raison)

| # | Décision | Justification |
| --- | --- | --- |
| D-01 | Next.js 16 + Spring Boot 4 + PostgreSQL | Stack déjà initialisée dans le dépôt ; voir doc 01 §1.6 |
| D-02 | API REST versionnée `/api/v1` | Exigence du brief (§20) et nécessité d'un client mobile futur |
| D-03 | JWT court + refresh token en cookie `HttpOnly` | Compromis sécurité/ergonomie ; évite de stocker un jeton durable dans le JS |
| D-04 | Numérotation applicative transactionnelle | Le brief impose des numéros lisibles (`DA-2026-00125`) ; une séquence PostgreSQL ne garantit pas l'absence de trou en cas de rollback |
| D-05 | Historique en table `audit_log` polymorphe | Une table par entité multiplierait les jointures ; le JSONB porte le contexte |
| D-06 | Documents polymorphes (`entity_type` + `entity_id`) | Une seule implémentation de stockage, d'autorisation et de quota |
| D-07 | Pas d'entité JPA exposée, DTO systématiques | Évite les fuites de données et les cycles de sérialisation |
| D-08 | Calcul du restant toujours en SQL agrégé | Aucun champ dénormalisé à maintenir, pas de dérive |

## 10.4 Points de vigilance pour la soutenance

1. **Ne pas promettre l'application mobile** : dire que l'API REST la rend possible, et le démontrer avec un appel `curl`/Postman.
2. **Assumer les écarts technologiques** (doc 01 §1.6) : le brief proposait Bootstrap et React, le dépôt utilise Next/Tailwind — c'est un choix argumenté, pas un oubli.
3. **Montrer la traçabilité avant les écrans** : la question §22 est le cœur de l'évaluation ; la timeline d'une demande clôturée est la meilleure démonstration.
4. **Dire ce qui n'est pas fait** : signature électronique, emails, mobile. Un périmètre assumé vaut mieux qu'une fonctionnalité à moitié démontrée.
5. **Chiffrer** : 62,5 jours planifiés, 12 sprints, 7 jalons — le jury attend un planning, pas une liste de courses.

## 10.5 Prochaine action immédiate

Après validation de ce document :

1. Créer la branche `feat/socle` et exécuter `T0.1` → `T0.4` (sprint S0).
2. Vérifier la compatibilité de `springdoc-openapi` avec Spring Boot 4 **le premier jour** (risque identifié en 07 §7.14).
3. Poser le `compose.yaml` corrigé (`POSTGRES_DB=projet_gest`, volume, healthcheck) et la première migration Flyway.
