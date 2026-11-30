"use client";

import { useQuery } from "@tanstack/react-query";
import type { ColumnDef } from "@tanstack/react-table";
import { Add01Icon, Download04Icon, File02Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import Link from "next/link";
import { Suspense, useEffect, useMemo, useState } from "react";
import { DataTable } from "@/components/data-table/data-table";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { buttonVariants, Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { qk } from "@/lib/api/query-keys";
import { listCategories, listRequests, downloadCsv, type RequestSummary } from "@/lib/api/resources";
import { formatDate, formatMoney } from "@/lib/format";
import { priorities, statusOf } from "@/lib/status";

const STATUS_OPTIONS = [
  ["BROUILLON", "Brouillon"],
  ["EN_ATTENTE_VALIDATION", "En attente de validation"],
  ["VALIDEE", "Validée"],
  ["REJETEE", "Rejetée"],
  ["CONSULTATION_FOURNISSEURS", "Consultation fournisseurs"],
  ["DEVIS_RECUS", "Devis reçus"],
  ["COMMANDE_PASSEE", "Commande passée"],
  ["RECEPTIONNEE", "Réceptionnée"],
  ["AFFECTEE", "Affectée"],
  ["CLOTUREE", "Clôturée"],
] as const;

function RequestsView() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  const q = searchParams.get("q") ?? "";
  const status = searchParams.get("status") ?? "";
  const categoryId = searchParams.get("category") ?? "";
  const from = searchParams.get("from") ?? "";
  const to = searchParams.get("to") ?? "";
  const page = Number(searchParams.get("page") ?? "0");

  const [search, setSearch] = useState(q);

  const update = (patch: Record<string, string | number | undefined>) => {
    const params = new URLSearchParams(searchParams.toString());
    Object.entries(patch).forEach(([key, value]) => {
      if (value === undefined || value === "" || value === 0) {
        params.delete(key);
      } else {
        params.set(key, String(value));
      }
    });
    if (!("page" in patch)) params.delete("page");
    const query = params.toString();
    router.replace(query ? `${pathname}?${query}` : pathname);
  };

  useEffect(() => {
    const timer = setTimeout(() => {
      if (search !== q) update({ q: search });
    }, 350);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search]);

  const categoriesQuery = useQuery({
    queryKey: qk.catalog.categories(true),
    queryFn: () => listCategories(true),
    staleTime: 5 * 60_000,
  });

  const requestsQuery = useQuery({
    queryKey: qk.requests.list({ q, status, categoryId, from, to }, { page, size: 20 }),
    queryFn: () => listRequests({ q, status, categoryId, from, to, page, size: 20 }),
  });

  const columns = useMemo<ColumnDef<RequestSummary, unknown>[]>(
    () => [
      {
        accessorKey: "requestNumber",
        header: "N° demande",
        cell: ({ row }) =>
          row.original.requestNumber ? (
            <span className="font-mono text-xs">{row.original.requestNumber}</span>
          ) : (
            <span className="text-xs text-muted-foreground italic">brouillon</span>
          ),
      },
      {
        accessorKey: "subject",
        header: "Objet",
        cell: ({ row }) => (
          <div className="flex flex-col">
            <span className="font-medium">{row.original.subject}</span>
            <span className="text-[0.6875rem] text-muted-foreground">{row.original.category?.name ?? "—"}</span>
          </div>
        ),
      },
      {
        accessorKey: "requester",
        header: "Demandeur",
        cell: ({ row }) => `${row.original.requester.firstName} ${row.original.requester.lastName}`,
      },
      {
        accessorKey: "agency",
        header: "Service / agence",
        cell: ({ row }) => (
          <div className="text-xs">
            <div>{row.original.service?.name ?? "—"}</div>
            <div className="text-muted-foreground">{row.original.agency?.name ?? ""}</div>
          </div>
        ),
      },
      {
        accessorKey: "requestDate",
        header: "Date",
        cell: ({ row }) => <span className="text-xs">{formatDate(row.original.requestDate)}</span>,
      },
      {
        accessorKey: "estimatedBudget",
        header: "Budget",
        cell: ({ row }) => <span className="tabular-nums">{formatMoney(row.original.estimatedBudget)}</span>,
      },
      {
        accessorKey: "priority",
        header: "Priorité",
        cell: ({ row }) => {
          const priority = priorities[row.original.priority];
          return <Badge variant={priority.variant}>{priority.label}</Badge>;
        },
      },
      {
        accessorKey: "status",
        header: "Statut",
        cell: ({ row }) => {
          const info = statusOf(row.original.status);
          return <Badge variant={info.variant}>{info.label}</Badge>;
        },
      },
    ],
    [],
  );

  const filtersActive = Boolean(q || status || categoryId || from || to);

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Demandes d'achat"
        description="De l'expression du besoin à la clôture : chaque demande porte un numéro, un budget et un historique."
        actions={
          <div className="flex items-center gap-2">
            <Button variant="outline" size="default" onClick={() => void downloadCsv("requests")}>
              <HugeiconsIcon icon={Download04Icon} className="size-3.5" />
              Export CSV
            </Button>
            <Link href="/demandes/nouvelle" className={buttonVariants({ size: "default" })}>
              <HugeiconsIcon icon={Add01Icon} className="size-3.5" />
              Nouvelle demande
            </Link>
          </div>
        }
      />

      <div className="flex flex-wrap items-end gap-2">
        <div className="w-full max-w-xs">
          <Input
            placeholder="Numéro ou objet"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            aria-label="Rechercher une demande"
          />
        </div>
        <div className="w-56">
          <Select value={status} onChange={(event) => update({ status: event.target.value })} aria-label="Statut">
            <option value="">Tous les statuts</option>
            {STATUS_OPTIONS.map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </Select>
        </div>
        <div className="w-52">
          <Select value={categoryId} onChange={(event) => update({ category: event.target.value })} aria-label="Catégorie">
            <option value="">Toutes les catégories</option>
            {(categoriesQuery.data ?? []).map((category) => (
              <option key={category.id} value={category.id}>
                {category.label}
              </option>
            ))}
          </Select>
        </div>
        <div className="flex items-center gap-1">
          <Input
            type="date"
            className="w-36"
            value={from}
            onChange={(event) => update({ from: event.target.value })}
            aria-label="Date de début"
          />
          <span className="text-xs text-muted-foreground">→</span>
          <Input
            type="date"
            className="w-36"
            value={to}
            onChange={(event) => update({ to: event.target.value })}
            aria-label="Date de fin"
          />
        </div>
        {filtersActive ? (
          <Button variant="ghost" size="sm" onClick={() => router.replace(pathname)}>
            Réinitialiser
          </Button>
        ) : null}
      </div>

      {requestsQuery.isError ? (
        <ErrorState error={requestsQuery.error} onRetry={() => void requestsQuery.refetch()} />
      ) : (
        <DataTable
          columns={columns}
          data={requestsQuery.data?.content ?? []}
          totalElements={requestsQuery.data?.totalElements ?? 0}
          page={page}
          size={20}
          onPageChange={(next) => update({ page: next })}
          isLoading={requestsQuery.isPending}
          onRowClick={(request) => router.push(`/demandes/${request.id}`)}
          emptyTitle={filtersActive ? "Aucune demande pour ces filtres" : "Aucune demande pour le moment"}
          emptyDescription={
            filtersActive
              ? "Ajustez la recherche ou réinitialisez les filtres."
              : "Les demandes créées apparaîtront ici, avec leur numéro et leur statut."
          }
          emptyAction={
            filtersActive ? undefined : (
              <span className="inline-flex items-center gap-1.5 text-xs text-muted-foreground">
                <HugeiconsIcon icon={File02Icon} className="size-3.5" />
                Création disponible au sprint S4
              </span>
            )
          }
        />
      )}
    </div>
  );
}

export default function RequestsPage() {
  return (
    <Suspense
      fallback={
        <div className="flex flex-col gap-3">
          <Skeleton className="h-8 w-64" />
          <Skeleton className="h-10 w-full" />
          <Skeleton className="h-64 w-full" />
        </div>
      }
    >
      <RequestsView />
    </Suspense>
  );
}
