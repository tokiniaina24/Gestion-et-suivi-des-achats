"use client";

import { useQuery } from "@tanstack/react-query";
import type { ColumnDef } from "@tanstack/react-table";
import { Add01Icon, Download04Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useMemo, useState } from "react";
import { DataTable } from "@/components/data-table/data-table";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { SidePanel } from "@/components/ui/side-panel";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/features/auth/auth-context";
import { AssignmentForm } from "@/features/assignments/assignment-form";
import { listAssignments, downloadCsv, type Assignment } from "@/lib/api/resources";
import { formatDate } from "@/lib/format";
import { assignmentStatusOf, conditionOf } from "@/lib/status";

function ParcView() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const { hasRole } = useAuth();
  const canManage = hasRole("GESTIONNAIRE", "ADMINISTRATEUR");

  const q = searchParams.get("q") ?? "";
  const status = searchParams.get("status") ?? "";
  const condition = searchParams.get("condition") ?? "";
  const page = Number(searchParams.get("page") ?? "0");

  const [search, setSearch] = useState(q);
  const [panelOpen, setPanelOpen] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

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

  useEffect(() => {
    const timer = setTimeout(() => {
      if (search !== q) update({ q: search });
    }, 350);
    return () => clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search]);

  const assignmentsQuery = useQuery({
    queryKey: ["assignments", "list", { q, status, condition, page }],
    queryFn: () => listAssignments({ q, status, condition, page, size: 20 }),
  });

  const columns = useMemo<ColumnDef<Assignment, unknown>[]>(
    () => [
      {
        accessorKey: "inventoryNumber",
        header: "N° inventaire",
        cell: ({ row }) => <span className="font-mono text-xs">{row.original.inventoryNumber}</span>,
      },
      {
        accessorKey: "assetName",
        header: "Bien",
        cell: ({ row }) => (
          <div className="flex flex-col">
            <span className="font-medium">{row.original.assetName}</span>
            <span className="text-[0.6875rem] text-muted-foreground">
              {row.original.categoryCode ?? "—"}
            </span>
          </div>
        ),
      },
      {
        accessorKey: "holder",
        header: "Détenteur",
        cell: ({ row }) => (
          <span className="text-xs">{row.original.holder?.name ?? "— service —"}</span>
        ),
      },
      {
        accessorKey: "service",
        header: "Service / agence",
        cell: ({ row }) => (
          <div className="text-xs">
            <div>{row.original.service?.name ?? "—"}</div>
            <div className="text-muted-foreground">{row.original.agency?.name ?? ""}</div>
          </div>
        ),
      },
      {
        accessorKey: "condition",
        header: "État",
        cell: ({ row }) => {
          const info = conditionOf(row.original.condition);
          return <Badge variant={info.variant}>{info.label}</Badge>;
        },
      },
      {
        accessorKey: "status",
        header: "Statut",
        cell: ({ row }) => {
          const info = assignmentStatusOf(row.original.status);
          return <Badge variant={info.variant}>{info.label}</Badge>;
        },
      },
      {
        accessorKey: "assignedOn",
        header: "Affecté le",
        cell: ({ row }) => <span className="text-xs">{formatDate(row.original.assignedOn)}</span>,
      },
    ],
    [],
  );

  const filtersActive = Boolean(q || status || condition);

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Parc"
        description="Biens inventoriés après réception : détenteur, service, état et historique des affectations."
        actions={
          canManage ? (
            <div className="flex items-center gap-2">
              <Button variant="outline" size="sm" onClick={() => void downloadCsv("assets")}>
                <HugeiconsIcon icon={Download04Icon} className="size-3.5" />
                Export CSV
              </Button>
              <Button size="sm" onClick={() => setPanelOpen(true)}>
                <HugeiconsIcon icon={Add01Icon} className="size-3.5" />
                Affecter un bien
              </Button>
            </div>
          ) : (
            <Button variant="outline" size="sm" onClick={() => void downloadCsv("assets")}>
              <HugeiconsIcon icon={Download04Icon} className="size-3.5" />
              Export CSV
            </Button>
          )
        }
      />

      {notice ? (
        <p className="rounded-md border border-emerald-500/30 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-700 dark:text-emerald-400">
          {notice}
        </p>
      ) : null}

      <div className="flex flex-wrap items-end gap-2">
        <div className="w-full max-w-xs">
          <Input
            placeholder="N° inventaire, bien ou détenteur"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            aria-label="Rechercher un bien"
          />
        </div>
        <div className="w-44">
          <Select value={status} onChange={(event) => update({ status: event.target.value })} aria-label="Statut">
            <option value="">Tous les statuts</option>
            <option value="ACTIVE">Affecté</option>
            <option value="REVOQUEE">Révoqué</option>
            <option value="RETOURNEE">Retourné</option>
          </Select>
        </div>
        <div className="w-44">
          <Select
            value={condition}
            onChange={(event) => update({ condition: event.target.value })}
            aria-label="État"
          >
            <option value="">Tous les états</option>
            <option value="NEUF">Neuf</option>
            <option value="BON">Bon état</option>
            <option value="ENDOMMAGE">Endommagé</option>
            <option value="DEFECTUEUX">Défectueux</option>
          </Select>
        </div>
        {filtersActive ? (
          <Button variant="ghost" size="sm" onClick={() => router.replace(pathname)}>
            Réinitialiser
          </Button>
        ) : null}
      </div>

      {assignmentsQuery.isError ? (
        <ErrorState error={assignmentsQuery.error} onRetry={() => void assignmentsQuery.refetch()} />
      ) : (
        <DataTable
          columns={columns}
          data={assignmentsQuery.data?.content ?? []}
          totalElements={assignmentsQuery.data?.totalElements ?? 0}
          page={page}
          size={20}
          onPageChange={(next) => update({ page: next })}
          isLoading={assignmentsQuery.isPending}
          onRowClick={(assignment) => router.push(`/parc/${assignment.id}`)}
          emptyTitle={filtersActive ? "Aucun bien pour ces filtres" : "Aucun bien inventorié"}
          emptyDescription={
            filtersActive
              ? "Ajustez la recherche ou réinitialisez les filtres."
              : "Les biens durables affectés après réception apparaîtront ici."
          }
        />
      )}

      <SidePanel
        open={panelOpen}
        onClose={() => setPanelOpen(false)}
        title="Affecter un bien"
        description="Le numéro d'inventaire est proposé par le serveur si vous le laissez vide."
      >
        <AssignmentForm
          onDone={(message) => {
            setPanelOpen(false);
            setNotice(message);
            void assignmentsQuery.refetch();
          }}
        />
      </SidePanel>
    </div>
  );
}

export default function ParcPage() {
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
      <ParcView />
    </Suspense>
  );
}
