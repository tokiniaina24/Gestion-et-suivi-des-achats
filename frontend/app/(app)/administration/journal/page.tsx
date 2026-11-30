"use client";

import { useQuery } from "@tanstack/react-query";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { Suspense, useMemo } from "react";
import type { ColumnDef } from "@tanstack/react-table";
import { DataTable } from "@/components/data-table/data-table";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { listAuditLog, type AuditEntry } from "@/lib/api/resources";
import { formatDateTime } from "@/lib/format";

const ENTITY_OPTIONS = [
  ["DEMANDE", "Demande"],
  ["DEVIS", "Devis"],
  ["COMMANDE", "Commande"],
  ["RECEPTION", "Réception"],
  ["BIEN", "Bien"],
] as const;

function JournalView() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  const entityType = searchParams.get("entityType") ?? "";
  const action = searchParams.get("action") ?? "";
  const from = searchParams.get("from") ?? "";
  const to = searchParams.get("to") ?? "";
  const page = Number(searchParams.get("page") ?? "0");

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

  const journalQuery = useQuery({
    queryKey: ["audit-log", { entityType, action, from, to, page }],
    queryFn: () => listAuditLog({ entityType, action, from, to, page, size: 25 }),
  });

  const columns = useMemo<ColumnDef<AuditEntry, unknown>[]>(
    () => [
      {
        accessorKey: "createdAt",
        header: "Horodatage",
        cell: ({ row }) => (
          <span className="text-[0.6875rem] text-muted-foreground">{formatDateTime(row.original.createdAt)}</span>
        ),
      },
      {
        accessorKey: "entityType",
        header: "Entité",
        cell: ({ row }) => <Badge variant="secondary">{row.original.entityType}</Badge>,
      },
      {
        accessorKey: "action",
        header: "Action",
        cell: ({ row }) => <span className="font-mono text-xs">{row.original.action}</span>,
      },
      {
        accessorKey: "transition",
        header: "Transition",
        cell: ({ row }) => (
          <span className="text-xs">
            {row.original.statusBefore ?? "—"} → {row.original.statusAfter ?? "—"}
          </span>
        ),
      },
      { accessorKey: "actor", header: "Acteur", cell: ({ row }) => <span className="text-xs">{row.original.actor}</span> },
      {
        accessorKey: "payload",
        header: "Détail",
        cell: ({ row }) => (
          <span className="line-clamp-1 max-w-[16rem] text-[0.6875rem] text-muted-foreground" title={row.original.payload ?? ""}>
            {row.original.payload ?? "—"}
          </span>
        ),
      },
    ],
    [],
  );

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Journal d'audit"
        description="Toutes les actions métier, avec acteur, transition de statut et détail. Lecture seule."
      />

      <div className="flex flex-wrap items-end gap-2">
        <div className="w-44">
          <Select value={entityType} onChange={(event) => update({ entityType: event.target.value })} aria-label="Entité">
            <option value="">Toutes les entités</option>
            {ENTITY_OPTIONS.map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </Select>
        </div>
        <div className="w-44">
          <Input
            placeholder="Action (SUBMIT, APPROVE…)"
            defaultValue={action}
            onBlur={(event) => update({ action: event.target.value })}
            aria-label="Action"
          />
        </div>
        <Input type="date" className="w-36" value={from} onChange={(event) => update({ from: event.target.value })} aria-label="Du" />
        <Input type="date" className="w-36" value={to} onChange={(event) => update({ to: event.target.value })} aria-label="Au" />
        <Button variant="ghost" size="sm" onClick={() => router.replace(pathname)}>
          Réinitialiser
        </Button>
      </div>

      {journalQuery.isError ? (
        <ErrorState error={journalQuery.error} onRetry={() => void journalQuery.refetch()} />
      ) : (
        <DataTable
          columns={columns}
          data={journalQuery.data?.content ?? []}
          totalElements={journalQuery.data?.totalElements ?? 0}
          page={page}
          size={25}
          onPageChange={(next) => update({ page: next })}
          isLoading={journalQuery.isPending}
          emptyTitle="Aucune entrée"
          emptyDescription="Aucune action ne correspond à ces filtres."
        />
      )}
    </div>
  );
}

export default function JournalPage() {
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
      <JournalView />
    </Suspense>
  );
}
