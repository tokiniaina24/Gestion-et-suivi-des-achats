"use client";

import { useQuery } from "@tanstack/react-query";
import { Cancel01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { Suspense, useMemo, useState } from "react";
import { DataTable } from "@/components/data-table/data-table";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import {
  globalSearch,
  listAgencies,
  listCategories,
  listServices,
  listSuppliers,
  searchRequests,
  type RequestSummary,
  type SearchHit,
} from "@/lib/api/resources";
import { formatDate, formatMoney } from "@/lib/format";
import { priorities, statusOf } from "@/lib/status";
import type { ColumnDef } from "@tanstack/react-table";

const STATUS_OPTIONS = [
  ["BROUILLON", "Brouillon"],
  ["EN_ATTENTE_VALIDATION", "En attente"],
  ["VALIDEE", "Validée"],
  ["REJETEE", "Rejetée"],
  ["COMMANDE_PASSEE", "Commande passée"],
  ["RECEPTIONNEE", "Réceptionnée"],
  ["AFFECTEE", "Affectée"],
  ["CLOTUREE", "Clôturée"],
] as const;

const PRIORITY_OPTIONS = [
  ["BASSE", "Basse"],
  ["NORMALE", "Normale"],
  ["HAUTE", "Haute"],
  ["URGENTE", "Urgente"],
] as const;

const KIND_LABELS: Record<string, string> = {
  DEMANDE: "Demande",
  COMMANDE: "Commande",
  FOURNISSEUR: "Fournisseur",
  BIEN: "Bien",
};

function kindHref(hit: SearchHit): string {
  switch (hit.kind) {
    case "DEMANDE":
      return `/demandes/${hit.id}`;
    case "COMMANDE":
      return `/commandes/${hit.id}`;
    case "BIEN":
      return `/parc/${hit.id}`;
    default:
      return `/fournisseurs?q=${encodeURIComponent(hit.reference)}`;
  }
}

function SearchView() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  const q = searchParams.get("q") ?? "";
  const status = searchParams.get("status") ?? "";
  const priority = searchParams.get("priority") ?? "";
  const agencyId = searchParams.get("agencyId") ?? "";
  const serviceId = searchParams.get("serviceId") ?? "";
  const categoryId = searchParams.get("categoryId") ?? "";
  const supplierId = searchParams.get("supplierId") ?? "";
  const from = searchParams.get("from") ?? "";
  const to = searchParams.get("to") ?? "";
  const page = Number(searchParams.get("page") ?? "0");

  const [term, setTerm] = useState(q);

  const update = (patch: Record<string, string | number | undefined>) => {
    const params = new URLSearchParams(searchParams.toString());
    Object.entries(patch).forEach(([key, value]) => {
      if (value === undefined || value === "" || value === 0) params.delete(key);
      else params.set(key, String(value));
    });
    if (!("page" in patch)) params.delete("page");
    const query = params.toString();
    router.replace(query ? `${pathname}?${query}` : pathname);
  };

  const filters = { q, status, priority, agencyId, serviceId, categoryId, supplierId, from, to };

  const globalQuery = useQuery({
    queryKey: ["search", "global", q],
    queryFn: () => globalSearch(q),
    enabled: q.trim().length >= 2,
  });

  const advancedQuery = useQuery({
    queryKey: ["search", "advanced", filters, page],
    queryFn: () => searchRequests({ ...filters, page, size: 20 }),
  });

  const agenciesQuery = useQuery({ queryKey: ["organization", "agencies"], queryFn: () => listAgencies(false) });
  const servicesQuery = useQuery({ queryKey: ["organization", "services"], queryFn: () => listServices(false) });
  const categoriesQuery = useQuery({ queryKey: ["catalog", "categories"], queryFn: () => listCategories(true) });
  const suppliersQuery = useQuery({
    queryKey: ["suppliers", "options"],
    queryFn: () => listSuppliers({ size: 100 }),
    staleTime: 5 * 60_000,
  });

  const columns = useMemo<ColumnDef<RequestSummary, unknown>[]>(
    () => [
      {
        accessorKey: "requestNumber",
        header: "N°",
        cell: ({ row }) => <span className="font-mono text-xs">{row.original.requestNumber}</span>,
      },
      { accessorKey: "subject", header: "Objet" },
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
          const info = priorities[row.original.priority];
          return <Badge variant={info.variant}>{info.label}</Badge>;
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

  const activeChips = [
    q && { key: "q", label: `« ${q} »` },
    status && { key: "status", label: STATUS_OPTIONS.find(([value]) => value === status)?.[1] ?? status },
    priority && { key: "priority", label: `Priorité ${PRIORITY_OPTIONS.find(([value]) => value === priority)?.[1] ?? priority}` },
    agencyId && { key: "agencyId", label: agenciesQuery.data?.find((a) => a.id === agencyId)?.name ?? "Agence" },
    serviceId && { key: "serviceId", label: servicesQuery.data?.find((s) => s.id === serviceId)?.name ?? "Service" },
    categoryId && { key: "categoryId", label: categoriesQuery.data?.find((c) => c.id === categoryId)?.label ?? "Catégorie" },
    supplierId && { key: "supplierId", label: suppliersQuery.data?.content.find((s) => s.id === supplierId)?.companyName ?? "Fournisseur" },
    from && { key: "from", label: `Depuis ${from}` },
    to && { key: "to", label: `Jusqu'au ${to}` },
  ].filter(Boolean) as { key: string; label: string }[];

  const hits = globalQuery.data ?? [];

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Recherche"
        description="Recherche globale et recherche avancée sur neuf critères combinables. Les filtres restent dans l'URL."
      />

      <form
        className="flex flex-wrap items-end gap-2"
        onSubmit={(event) => {
          event.preventDefault();
          update({ q: term });
        }}
      >
        <div className="w-full max-w-md">
          <Input
            placeholder="Numéro, objet, fournisseur, numéro d'inventaire…"
            value={term}
            onChange={(event) => setTerm(event.target.value)}
            aria-label="Terme de recherche"
          />
        </div>
        <Button type="submit">Rechercher</Button>
        {activeChips.length > 0 ? (
          <Button type="button" variant="ghost" size="sm" onClick={() => router.replace(pathname)}>
            Tout effacer
          </Button>
        ) : null}
      </form>

      {activeChips.length > 0 ? (
        <div className="flex flex-wrap items-center gap-1.5">
          {activeChips.map((chip) => (
            <span
              key={chip.key}
              className="inline-flex items-center gap-1 rounded-full border border-border bg-muted/40 px-2 py-0.5 text-[0.6875rem]"
            >
              {chip.label}
              <button
                type="button"
                aria-label={`Retirer ${chip.label}`}
                onClick={() => update({ [chip.key]: undefined })}
                className="text-muted-foreground hover:text-foreground"
              >
                <HugeiconsIcon icon={Cancel01Icon} className="size-3" />
              </button>
            </span>
          ))}
        </div>
      ) : null}

      <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-4">
        <Select value={status} onChange={(event) => update({ status: event.target.value })} aria-label="Statut">
          <option value="">Tous les statuts</option>
          {STATUS_OPTIONS.map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </Select>
        <Select value={priority} onChange={(event) => update({ priority: event.target.value })} aria-label="Priorité">
          <option value="">Toutes priorités</option>
          {PRIORITY_OPTIONS.map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </Select>
        <Select value={agencyId} onChange={(event) => update({ agencyId: event.target.value })} aria-label="Agence">
          <option value="">Toutes les agences</option>
          {(agenciesQuery.data ?? []).map((agency) => (
            <option key={agency.id} value={agency.id}>
              {agency.name}
            </option>
          ))}
        </Select>
        <Select value={serviceId} onChange={(event) => update({ serviceId: event.target.value })} aria-label="Service">
          <option value="">Tous les services</option>
          {(servicesQuery.data ?? []).map((service) => (
            <option key={service.id} value={service.id}>
              {service.name}
            </option>
          ))}
        </Select>
        <Select value={categoryId} onChange={(event) => update({ categoryId: event.target.value })} aria-label="Catégorie">
          <option value="">Toutes les catégories</option>
          {(categoriesQuery.data ?? []).map((category) => (
            <option key={category.id} value={category.id}>
              {category.label}
            </option>
          ))}
        </Select>
        <Select value={supplierId} onChange={(event) => update({ supplierId: event.target.value })} aria-label="Fournisseur">
          <option value="">Tous les fournisseurs</option>
          {(suppliersQuery.data?.content ?? []).map((supplier) => (
            <option key={supplier.id} value={supplier.id}>
              {supplier.companyName}
            </option>
          ))}
        </Select>
        <Input type="date" value={from} onChange={(event) => update({ from: event.target.value })} aria-label="Du" />
        <Input type="date" value={to} onChange={(event) => update({ to: event.target.value })} aria-label="Au" />
      </div>

      {q.length >= 2 ? (
        <Card>
          <CardHeader>
            <CardTitle>Résultats rapides</CardTitle>
            <CardDescription>Demandes, commandes, fournisseurs et biens correspondant à « {q} ».</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-1.5">
            {globalQuery.isPending ? (
              <Skeleton className="h-24 w-full" />
            ) : hits.length === 0 ? (
              <p className="text-xs text-muted-foreground">Aucun résultat pour ce terme dans votre périmètre.</p>
            ) : (
              hits.map((hit) => (
                <Link
                  key={`${hit.kind}-${hit.id}`}
                  href={kindHref(hit)}
                  className="flex items-center justify-between gap-2 rounded-md border border-border px-3 py-2 text-xs hover:bg-muted/50"
                >
                  <div className="flex items-center gap-2">
                    <Badge variant="secondary">{KIND_LABELS[hit.kind] ?? hit.kind}</Badge>
                    <span className="font-mono">{hit.reference}</span>
                    <span>{hit.label}</span>
                  </div>
                  <span className="text-[0.6875rem] text-muted-foreground">{hit.detail}</span>
                </Link>
              ))
            )}
          </CardContent>
        </Card>
      ) : null}

      <DataTable
        columns={columns}
        data={advancedQuery.data?.content ?? []}
        totalElements={advancedQuery.data?.totalElements ?? 0}
        page={page}
        size={20}
        onPageChange={(next) => update({ page: next })}
        isLoading={advancedQuery.isPending}
        onRowClick={(request) => router.push(`/demandes/${request.id}`)}
        emptyTitle="Aucune demande ne correspond"
        emptyDescription="Retirez un filtre ou élargissez la période."
      />
    </div>
  );
}

export default function SearchPage() {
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
      <SearchView />
    </Suspense>
  );
}
