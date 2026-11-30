# Lancer le test E2E

Le parcours complet de l'application est couvert par un scénario Playwright unique : **demande → validation → devis → commande → réception → affectation → recherche**. Il s'exécute dans un vrai navigateur, contre l'application réellement démarrée (front, API, PostgreSQL), pas contre des mocks.

Fichier : `frontend/e2e/parcours-complet.spec.ts` — configuration : `frontend/playwright.config.ts`.

## 1. Prérequis

| Élément | Attendu |
| --- | --- |
| PostgreSQL 16 | conteneur `projet-gest-db`, base `projet_gest`, migrations V1 → V10 |
| API | `http://localhost:8080/api/v1` (`GET /system/info` répond) |
| Front | `http://localhost:3000` servi par `next start` (build de production) |
| Base de démonstration | comptes `demandeur@`, `responsable@`, `gestionnaire@example.mg` et fournisseurs/articles de démonstration |
| Chromium système | `/usr/sbin/chromium-browser` par défaut ; aucun `playwright install` nécessaire |

Le test se connecte avec les comptes de démonstration (mot de passe `Demo@2026x`) et crée ses propres données. Il ne fonctionne pas sur une base vide : les rôles, agences, services, catégories, articles et fournisseurs doivent être présents.

## 2. Démarrer l'application

```bash
# terminal 1 — base
podman start projet-gest-db

# terminal 2 — API (jar à jour)
cd backend
./mvnw -DskipTests package
java -jar target/projet_gest-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev

# terminal 3 — front (build puis serveur)
cd frontend
npm run build
npm run start
```

Vérification rapide avant de lancer le test :

```bash
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/api/v1/system/info   # 401 = API debout
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:3000/login                # 200 = front debout
```

## 3. Lancer le test

```bash
cd frontend
npm run e2e
```

Équivalent à `npx playwright test`. Durée observée : **12 à 20 s**. La configuration impose `workers: 1`, `retries: 0`, `headless: true`, une fenêtre 1400 × 1000 et un délai global de 120 s (180 s pour le scénario).

Sortie attendue :

```
Running 1 test using 1 worker
  ✓  1 parcours-complet.spec.ts:25:1 › demande → validation → devis → commande → réception → affectation (14.2s)
  1 passed
```

## 4. Options utiles

```bash
npx playwright test --headed                  # voir le navigateur travailler
npx playwright test -g "affectation"          # filtrer (ici le nom du test)
npx playwright test --trace on                # trace complète de l'exécution
npx playwright test --debug                   # pas-à-pas avec l'inspecteur
npx playwright test --repeat-each 3           # détecter une instabilité
npx playwright show-report                    # rapport HTML du dernier passage
```

Variables d'environnement :

| Variable | Défaut | Usage |
| --- | --- | --- |
| `E2E_BASE_URL` | `http://localhost:3000` | front sur un autre port ou une autre machine |
| `CHROMIUM_PATH` | `/usr/sbin/chromium-browser` | autre binaire Chromium |

```bash
E2E_BASE_URL=http://localhost:3001 CHROMIUM_PATH=/usr/bin/chromium npm run e2e
```

## 5. Ce que le scénario vérifie

1. **Demande** — le demandeur crée « E2E cartouches *stamp* », budget 400 000, une ligne de 4 × 100 000, puis « Enregistrer et soumettre ». Contrôle : redirection vers la fiche, statut « En attente de validation », numéro `DA-2026-…` affiché.
2. **Validation** — le responsable retrouve la demande dans `/validations`, approuve avec commentaire. Contrôle : message de confirmation « Demande DA-2026-… validée ».
3. **Devis** — le gestionnaire ajoute un devis à 380 000 (fournisseur du sélecteur, délai 7 jours). Contrôle : mention « meilleur prix ». Il retient le devis et crée la commande : numéro `BC-2026-…` et statut « Commande passée ».
4. **Commande** — envoi au fournisseur, confirmation, puis réception. Contrôle : `BR-2026-…`, bouton « Clôturer » disponible.
5. **Affectation** — dans `/parc`, « Affecter un bien » sur la ligne réceptionnée. Contrôle : numéro `INFO-2026-…`.
6. **Recherche** — recherche globale sur `INFO-2026`. Contrôle : URL `/recherche?q=INFO-2026` et bloc « Résultats rapides ».

Un échec à n'importe quelle étape fait échouer le test : c'est la garantie que les sprints précédents restent démontrables.

## 6. En cas d'échec

Les artefacts sont dans `frontend/test-results/` (capture à l'échec, trace) :

```bash
npx playwright show-trace test-results/<dossier>/trace.zip
npx playwright show-report
```

| Symptôme | Cause probable | Correction |
| --- | --- | --- |
| `Executable doesn't exist` | Chromium système absent | `CHROMIUM_PATH=/usr/bin/chromium npm run e2e` |
| Timeout sur `/login` | front arrêté ou mauvais port | vérifier `curl localhost:3000/login`, ou `E2E_BASE_URL` |
| 401/403 pendant le parcours | base sans comptes de démonstration | réappliquer les seeds, recréer les comptes |
| Bouton introuvable après soumission | demande restée en brouillon (validation côté API) | lire `test-results/`, vérifier les logs de l'API |
| `ECONNREFUSED 8080` | API arrêtée ou jar obsolète | relancer le jar, vérifier `GET /system/info` |

## 7. Nettoyage des données créées

Chaque passage laisse une demande `E2E cartouches …` et sa chaîne (devis, commande, réception, affectation). Pour revenir à l'état de démonstration :

```bash
podman exec projet-gest-db psql -U projet -d projet_gest -q -c "
delete from assignments where order_line_id in (
  select l.id from purchase_order_lines l join purchase_orders o on o.id = l.order_id
  join purchase_requests r on r.id = o.request_id where r.subject like 'E2E %');
delete from reception_lines where reception_id in (
  select rc.id from receptions rc join purchase_orders o on o.id = rc.order_id
  join purchase_requests r on r.id = o.request_id where r.subject like 'E2E %');
delete from receptions where order_id in (
  select o.id from purchase_orders o join purchase_requests r on r.id = o.request_id where r.subject like 'E2E %');
delete from purchase_order_lines where order_id in (
  select o.id from purchase_orders o join purchase_requests r on r.id = o.request_id where r.subject like 'E2E %');
delete from purchase_orders where request_id in (select id from purchase_requests where subject like 'E2E %');
delete from quotes where request_id in (select id from purchase_requests where subject like 'E2E %');
delete from approvals where request_id in (select id from purchase_requests where subject like 'E2E %');
delete from purchase_request_lines where request_id in (select id from purchase_requests where subject like 'E2E %');
delete from purchase_requests where subject like 'E2E %';
"
```

## 8. En intégration continue

Le scénario suppose trois services démarrés. Ordre minimal pour un job :

```bash
podman start projet-gest-db                 # ou service postgresql + migrations Flyway
java -jar backend/target/projet_gest-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev &
(cd frontend && npm ci && npm run build && npm run start &)

# attente de disponibilité (API : 401 attendu, front : 200)
until curl -s -o /dev/null http://localhost:8080/api/v1/system/info; do sleep 2; done
until [ "$(curl -s -o /dev/null -w '%{http_code}' http://localhost:3000/login)" = "200" ]; do sleep 2; done

(cd frontend && npx playwright test)
```

Sur un runner sans Chromium système, remplacer `CHROMIUM_PATH` par le binaire fourni par l'image, ou installer les navigateurs Playwright (`npx playwright install --with-deps chromium`) et retirer `executablePath`.
