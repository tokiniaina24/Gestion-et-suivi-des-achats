# 06 — Architecture frontend (Next.js 16)

## 6.1 Principes

1. **App Router**, rendu serveur par défaut, composants clients uniquement là où il y a de l'interactivité (`"use client"`).
2. **Les données métier authentifiées sont chargées côté client** avec TanStack Query : le shell (layout, navigation, en-têtes) reste statique, les écrans de données gèrent leurs propres états de chargement/erreur. Cela évite de propager les cookies dans chaque rendu serveur et simplifie le rafraîchissement du token.
3. **Aucune règle métier dans le front** : les droits sont masqués pour l'ergonomie, jamais appliqués ; les totaux et statuts viennent du serveur.
4. **Une seule source de vérité pour les types** : `lib/api/types.ts`, aligné sur le document 05.
5. **Aucun `fetch` sauvage** : tout passe par `lib/api/client.ts` (gestion d'erreur, refresh, typage).

> ⚠️ Le projet a `cacheComponents: true` et `partialPrefetching: true` dans `next.config.ts`. Conséquence : tout accès à une donnée non cachée dans un composant serveur doit être sous un `<Suspense>` (ou dans un `page.tsx` couvert par `loading.tsx`). Notre choix de charger les données authentifiées côté client rend cette contrainte quasi inexistante : les pages sont des coquilles statiques.

## 6.2 Arborescence cible

```
frontend/
├── app/
│   ├── layout.tsx                     # racine : fonts, <html lang="fr">, providers
│   ├── globals.css                    # Tailwind v4 + tokens shadcn
│   ├── (auth)/
│   │   ├── layout.tsx                 # carte centrée, sans navigation
│   │   ├── login/page.tsx
│   │   └── mot-de-passe-oublie/page.tsx   # P2
│   ├── (app)/
│   │   ├── layout.tsx                 # sidebar + topbar + <Providers>
│   │   ├── page.tsx                   # tableau de bord
│   │   ├── demandes/
│   │   │   ├── page.tsx               # liste + filtres
│   │   │   ├── nouvelle/page.tsx      # formulaire
│   │   │   └── [id]/
│   │   │       ├── page.tsx           # détail + timeline
│   │   │       └── modifier/page.tsx
│   │   ├── validations/page.tsx
│   │   ├── commandes/
│   │   │   ├── page.tsx
│   │   │   └── [id]/page.tsx          # détail + réceptions + affectations
│   │   ├── receptions/[id]/page.tsx
│   │   ├── parc/
│   │   │   ├── page.tsx
│   │   │   └── [id]/page.tsx
│   │   ├── fournisseurs/
│   │   │   ├── page.tsx
│   │   │   └── [id]/page.tsx
│   │   ├── references/
│   │   │   ├── articles/page.tsx
│   │   │   └── categories/page.tsx
│   │   ├── administration/
│   │   │   ├── utilisateurs/page.tsx
│   │   │   ├── agences/page.tsx
│   │   │   ├── services/page.tsx
│   │   │   ├── parametres/page.tsx
│   │   │   └── journal/page.tsx
│   │   ├── recherche/page.tsx
│   │   └── profil/page.tsx
│   └── not-found.tsx
├── proxy.ts                           # garde de routes (ex-middleware, Next 16)
├── components/
│   ├── ui/                            # shadcn (base-mira) : button, input, table…
│   ├── layout/                        # sidebar, topbar, breadcrumbs, user-menu
│   ├── data-table/                    # DataTable générique (TanStack Table)
│   └── feedback/                      # empty-state, error-state, skeletons
├── features/
│   ├── auth/            {api.ts, hooks.ts, schemas.ts, components/}
│   ├── requests/        {api.ts, queries.ts, hooks.ts, schemas.ts, components/}
│   ├── approvals/
│   ├── quotes/
│   ├── orders/
│   ├── receptions/
│   ├── assets/
│   ├── suppliers/
│   ├── catalog/
│   ├── users/
│   ├── dashboard/
│   └── notifications/
├── lib/
│   ├── api/{client.ts, types.ts, errors.ts, query-keys.ts}
│   ├── format.ts                      # montants MGA, dates, pourcentages
│   ├── permissions.ts                 # helpers d'affichage selon les rôles
│   └── utils.ts
└── hooks/                             # hooks transverses (use-debounce, use-media-query)
```

Règle : un module `features/<domaine>` ne dépend jamais d'un autre module `features/*` ; ce qui est partagé remonte dans `components/` ou `lib/`.

## 6.3 Routes

| Route | Écran | Données | Accès |
| --- | --- | --- | --- |
| `/login` | Connexion | `POST /auth/login` | public |
| `/` | Tableau de bord | `GET /dashboard/*` | tous |
| `/demandes` | Liste des demandes + filtres | `GET /purchase-requests` | tous (périmètre) |
| `/demandes/nouvelle` | Formulaire de création | `GET /items`, `/categories`, `/suppliers` | DEMANDEUR+ |
| `/demandes/[id]` | Détail, timeline, devis, documents | `GET /purchase-requests/{id}`, `/timeline`, `/quotes` | périmètre |
| `/demandes/[id]/modifier` | Édition brouillon | idem | auteur/ADMIN |
| `/validations` | File d'attente | `GET /approvals/pending` | RESPONSABLE |
| `/commandes` | Liste | `GET /purchase-orders` | tous |
| `/commandes/[id]` | Détail + réceptions + affectations | `GET /purchase-orders/{id}` | périmètre |
| `/commandes/[id]/reception` | Formulaire de réception | idem | GESTIONNAIRE |
| `/receptions/[id]` | Détail réception | `GET /receptions/{id}` | périmètre |
| `/parc` | Inventaire filtrable | `GET /assignments` | tous |
| `/parc/[id]` | Fiche bien + cycle de vie | `GET /assignments/{id}` | périmètre |
| `/fournisseurs` | Liste + fiche latérale | `GET /suppliers` | tous |
| `/fournisseurs/[id]` | Fiche + historique d'achats | `GET /suppliers/{id}` | tous |
| `/references/*` | Articles, catégories | `GET /items`, `/categories` | ADMIN (écriture) |
| `/administration/utilisateurs` | CRUD utilisateurs | `/users` | ADMIN |
| `/administration/journal` | Journal d'audit | `/audit-log` | ADMIN, AUDITEUR |
| `/administration/parametres` | Paramétrage (seuils, notifications, documents) | `/settings` | ADMIN |
| `/recherche` | Recherche globale | `/search` | tous |

Chaque route protégée redirige vers `/login?next=<path>` si le refresh token est absent (garde `proxy.ts`), et affiche un écran 403 explicite si l'API répond `ACCESS_DENIED`.

## 6.4 Authentification côté client

```
Navigateur                    Next (proxy.ts)              Spring
   │  GET /demandes                │                          │
   ├──────────────────────────────►│ cookie refresh ?         │
   │                               │  non → 302 /login        │
   │                               │  oui → laisse passer     │
   │  hydrate → AuthProvider       │                          │
   │  POST /auth/refresh (cookie)  ├─────────────────────────►│ 200 {accessToken}
   │  accessToken en mémoire       │                          │
   │  GET /api/v1/purchase-requests (Bearer)                 │
```

- Le **refresh token** est un cookie `HttpOnly; SameSite=Lax; Path=/` posé par Spring → inaccessible au JS (protection XSS). Le chemin est `/` et non `/api/v1/auth` : `proxy.ts` doit pouvoir constater sa présence pour rediriger un visiteur anonyme.
- L'**access token** vit en mémoire (contexte React) : il disparaît au rechargement, ce qui est voulu → il est re-obtenu par `POST /auth/refresh` au montage de `AuthProvider`.
- `client.ts` intercepte un `401 TOKEN_EXPIRED` : un seul refresh concurrent (promesse partagée), puis rejoue la requête initiale ; si le refresh échoue → purge du contexte + redirection `/login`.
- `proxy.ts` ne fait qu'une vérification de présence de cookie (pas de décodage JWT) : c'est un confort de navigation, **pas** une sécurité.
- Le logout appelle `POST /auth/logout` puis redirige.

## 6.5 Couche données

```ts
// lib/api/client.ts (extrait)
export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await fetch(`${process.env.NEXT_PUBLIC_API_URL}${path}`, {
    ...init,
    credentials: "include",
    headers: {
      "Content-Type": "application/json",
      ...(getAccessToken() ? { Authorization: `Bearer ${getAccessToken()}` } : {}),
      ...init.headers,
    },
  });
  if (!res.ok) throw await toApiError(res); // {code, title, detail, fieldErrors, status}
  return res.status === 204 ? (undefined as T) : res.json();
}
```

**Clés de requête** (`lib/api/query-keys.ts`) — hiérarchiques pour invalider large :

```ts
export const qk = {
  requests: {
    all: ["requests"] as const,
    list: (f: RequestFilters) => ["requests", "list", f] as const,
    detail: (id: string) => ["requests", "detail", id] as const,
    timeline: (id: string) => ["requests", "timeline", id] as const,
    quotes: (id: string) => ["requests", "quotes", id] as const,
  },
  orders: { all: ["orders"] as const, detail: (id: string) => ["orders", id] as const },
  dashboard: (f: DashboardFilters) => ["dashboard", f] as const,
  notifications: { unread: ["notifications", "unread"] as const },
};
```

**Conventions**

- `staleTime` 30 s par défaut ; 5 min pour les référentiels (catégories, articles, agences) ; `refetchOnWindowFocus: false` sur les listes lourdes.
- Pagination serveur : le `page` et les filtres font partie de la clé → navigation arrière instantanée depuis le cache.
- Filtres dans l'URL via `useSearchParams` (les `searchParams` de page sont asynchrones en Next 16 : `await props.searchParams`).
- Après mutation : `queryClient.invalidateQueries` sur la clé parente (`qk.requests.all`) — pas de mise à jour manuelle du cache sauf pour les notifications (optimiste).
- Mutations avec `useMutation` + `onSuccess: toast.success(...)` ; les erreurs 422 sont mappées champ par champ via `fieldErrors` sur le formulaire.

## 6.6 Formulaires

- **react-hook-form** + **zod** (`@hookform/resolvers`) — à ajouter aux dépendances.
- Un schéma zod par formulaire dans `features/<domaine>/schemas.ts`, miroir des règles métier (`BR-*`) : justification ≥ 20 caractères, quantité > 0, au moins une ligne, montants ≥ 0.
- Le formulaire de demande gère un tableau de lignes (`useFieldArray`) : ajout/suppression, sous-total par ligne, total général **affiché** mais recalculé serveur.
- Validation à la soumission + à la sortie de champ ; messages en français sous le champ.
- Boutons désactivés pendant la mutation (`isPending`), double-soumission impossible.
- Brouillon : sauvegarde explicite (pas d'autosave en v1).

## 6.7 Composants et conventions d'interface

**Kit** : shadcn style `base-mira` sur Base UI (`@base-ui/react`), icônes `@hugeicons/react`, thème Tailwind v4 par variables CSS (`--primary`, `--muted`, etc. déjà définies dans `globals.css`). Ne pas coder de couleurs en dur.

Composants à installer (`npx shadcn@latest add …`) : `button input label textarea select checkbox radio-group dialog sheet dropdown-menu table tabs badge card breadcrumb avatar separator skeleton tooltip popover command calendar sonner alert-dialog progress scroll-area sidebar`.

> **État S0** : les primitives nécessaires au socle (`table`, `badge`, `skeleton`, `input`, `card`) ont été écrites à la main sur les mêmes jetons, sans passer par la CLI — elle réécrit `globals.css` du thème `base-mira` et le coût de revue dépasse le gain pour cinq composants. TanStack Table est **épinglé en v8** (`^8.21.3`) : la v9 remplace `useReactTable` par `useTable`/`tableFeatures`, incompatible avec la majorité des exemples et du support. Le composant `DataTable` porte un `eslint-disable react-hooks/incompatible-library` explicite (React Compiler ne peut pas mémoïser les fonctions de la table).

Composants spécifiques à écrire :

| Composant | Rôle |
| --- | --- |
| `DataTable` | Tri, sélection, colonnes configurables, pagination serveur, état vide, export |
| `StatusBadge` | Une couleur et un libellé par statut (table de correspondance unique) |
| `Money` | `12 500 000 Ar` via `Intl.NumberFormat("fr-MG")` |
| `DateText` | `12 oct. 2026` + `title` avec l'heure exacte |
| `Timeline` | Frise verticale des événements d'audit (icône par action, acteur, date) |
| `DocumentList` | Upload (drag & drop), liste, téléchargement, suppression |
| `ConfirmDialog` | Confirmation des actions irréversibles avec conséquences explicites |
| `FilterBar` | Filtres actifs sous forme de puces retirables |
| `EmptyState` / `ErrorState` | Message + action de sortie |
| `KpiCard`, `ChartCard` | Tableau de bord (Recharts à ajouter) |

**Statuts → couleurs** (source unique `lib/status.ts`) :

| Famille | Statuts | Ton |
| --- | --- | --- |
| Neutre | `BROUILLON`, `PREPAREE` | gris |
| En cours | `SOUMISE`, `EN_ATTENTE_VALIDATION`, `CONSULTATION_FOURNISSEURS`, `DEVIS_RECUS`, `FOURNISSEUR_RETENU`, `COMMANDE_PASSEE`, `ENVOYEE`, `CONFIRMEE` | bleu |
| Succès | `VALIDEE`, `LIVREE`, `LIVREE_PARTIELLEMENT`, `RECEPTIONNEE`, `AFFECTEE`, `CLOTUREE` | vert |
| Alerte | `REJETEE`, `ANNULEE`, `ENDOMMAGE`, `DEFECTUEUX` | rouge/ambre |

Le libellé affiché est toujours le français du brief (« En attente de validation »), jamais le code technique.

## 6.8 États d'écran

Chaque écran de liste implémente les quatre états :

1. **Chargement** : skeleton de tableau (pas de spinner plein écran).
2. **Vide** : « Aucune demande pour ces filtres » + bouton « Créer une demande » ou « Réinitialiser les filtres ».
3. **Erreur** : message traduit + bouton « Réessayer » (`refetch`).
4. **Nominal** : tableau + pagination + compteur total.

Détail d'une entité : si `404`, écran « Introuvable ou hors de votre périmètre » — on ne distingue jamais les deux cas.

## 6.9 Visibilité selon les rôles

`lib/permissions.ts` expose des prédicats (`canCreateRequest(user)`, `canValidate(user)`, `canManageOrders(user)`) utilisés pour masquer les boutons et les entrées de menu. Ces prédicats **ne remplacent pas** les contrôles serveur ; un composant qui afficherait une action interdite doit rester inoffensif (l'API refusera).

## 6.10 Performance et qualité

- `next/image` pour les rares images ; pas d'image lourde dans les listes.
- Import dynamique des graphiques (`recharts`) et de l'éditeur de documents.
- Préchargement (`<Link prefetch>`) sur la navigation principale uniquement.
- Composants serveur pour le layout, la sidebar et les pages statiques ; `"use client"` limité aux feuilles interactives.
- Pas de `useEffect` pour charger des données : uniquement TanStack Query.
- `strict: true` déjà actif ; interdiction de `any` implicite ; `unknown` + validation aux frontières.

## 6.11 Tests

| Niveau | Outil | Périmètre |
| --- | --- | --- |
| Unitaire | Vitest + Testing Library | `lib/format.ts`, `permissions.ts`, schémas zod, `StatusBadge` |
| Composant | Testing Library + MSW | `DataTable`, formulaire de demande, formulaire de réception |
| E2E | Playwright | Parcours complet du document 09 (voir T10.1) |

## 6.12 Configuration

```bash
# frontend/.env.local
NEXT_PUBLIC_API_URL=http://localhost:8080/api/v1
```

- `NEXT_PUBLIC_*` uniquement pour des valeurs publiques (URL d'API).
- Aucun secret côté client.
- CORS Spring autorise `http://localhost:3000` avec `allowCredentials=true`.
- En production derrière un reverse proxy, front et API sur le même domaine (`/api` → Spring) : les cookies `SameSite=Lax` fonctionnent sans configuration supplémentaire.
