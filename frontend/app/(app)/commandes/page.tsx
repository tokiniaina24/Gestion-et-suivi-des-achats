"use client";

import { useQuery } from "@tanstack/react-query";
import type { ColumnDef } from "@tanstack/react-table";
import { TruckDeliveryIcon, Download04Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useMemo, useState } from "react";
import { DataTable } from "@/components/data-table/data-table";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { listOrders, downloadCsv, type Order } from "@/lib/api/resources";
import { formatDate, formatMoney } from "@/lib/format";
import { orderStatusOf } from "@/lib/status";

const STATUS_OPTIONS = [
  ["PREPAREE", "Préparée"],
  ["ENVOYEE", "Envoyée"],
  ["CONFIRMEE", "Confirmée"],
  ["LIVREE_PARTIELLEMENT", "Livrée partiellement"],
  ["LIVREE", "Livrée"],
  ["CLOTUREE", "Clôturée"],
  ["ANNULEE", "Annulée"],
] as const;

function OrdersView() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  const q = searchParams.get("q") ?? "";
  const status = searchParams.get("status") ?? "";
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

  const ordersQuery = useQuery({
    queryKey: ["orders", "list", { q, status, from, to, page }],
    queryFn: () => listOrders({ q, status, from, to, page, size: 20 }),
  });

  const columns = useMemo<ColumnDef<Order, unknown>[]>(
    () => [
      {
        accessorKey: "orderNumber",
        header: "N° commande",
        cell: ({ row }) => <span className="font-mono text-xs">{row.original.orderNumber}</span>,
      },
      {
        accessorKey: "supplier",
        header: "Fournisseur",
        cell: ({ row }) => <span className="font-medium">{row.original.supplier.companyName}</span>,
      },
      {
        accessorKey: "requestNumber",
        header: "Demande",
        cell: ({ row }) => (
          <Link
            href={`/demandes/${row.original.requestId}`}
            className="font-mono text-xs text-muted-foreground hover:underline"
            onClick={(event) => event.stopPropagation()}
          >
            {row.original.requestNumber}
          </Link>
        ),
      },
      {
        accessorKey: "orderDate",
        header: "Date",
        cell: ({ row }) => <span className="text-xs">{formatDate(row.original.orderDate)}</span>,
      },
      {
        accessorKey: "expectedDelivery",
        header: "Livraison prévue",
        cell: ({ row }) => (
          <span className="text-xs">
            {row.original.expectedDelivery ? formatDate(row.original.expectedDelivery) : "—"}
          </span>
        ),
      },
      {
        accessorKey: "totalAmount",
        header: "Montant",
        cell: ({ row }) => <span className="tabular-nums">{formatMoney(row.original.totalAmount)}</span>,
      },
      {
        accessorKey: "status",
        header: "Statut",
        cell: ({ row }) => {
          const info = orderStatusOf(row.original.status);
          return <Badge variant={info.variant}>{info.label}</Badge>;
        },
      },
    ],
    [],
  );

  const filtersActive = Boolean(q || status || from || to);

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Commandes"
        description="Chaque commande découle d'un devis retenu : suivez son envoi, sa confirmation et sa livraison."
        actions={
          <Button variant="outline" size="default" onClick={() => void downloadCsv("orders")}>
            <HugeiconsIcon icon={Download04Icon} className="size-3.5" />
            Export CSV
          </Button>
        }
      />

      <div className="flex flex-wrap items-end gap-2">
        <div className="w-full max-w-xs">
          <Input
            placeholder="Numéro, fournisseur ou demande"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            aria-label="Rechercher une commande"
          />
        </div>
        <div className="w-52">
          <Select value={status} onChange={(event) => update({ status: event.target.value })} aria-label="Statut">
            <option value="">Tous les statuts</option>
            {STATUS_OPTIONS.map(([value, label]) => (
              <option key={value} value={value}>
                {label}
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

      {ordersQuery.isError ? (
        <ErrorState error={ordersQuery.error} onRetry={() => void ordersQuery.refetch()} />
      ) : (
        <DataTable
          columns={columns}
          data={ordersQuery.data?.content ?? []}
          totalElements={ordersQuery.data?.totalElements ?? 0}
          page={page}
          size={20}
          onPageChange={(next) => update({ page: next })}
          isLoading={ordersQuery.isPending}
          onRowClick={(order) => router.push(`/commandes/${order.id}`)}
          emptyTitle={filtersActive ? "Aucune commande pour ces filtres" : "Aucune commande pour le moment"}
          emptyDescription={
            filtersActive
              ? "Ajustez la recherche ou réinitialisez les filtres."
              : "Une commande est créée automatiquement lorsque vous retenez un devis."
          }
          emptyAction={
            filtersActive ? undefined : (
              <span className="inline-flex items-center gap-1.5 text-xs text-muted-foreground">
                <HugeiconsIcon icon={TruckDeliveryIcon} className="size-3.5" />
                Sélectionnez un devis depuis une demande validée
              </span>
            )
          }
        />
      )}
    </div>
  );
}

export default function OrdersPage() {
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
      <OrdersView />
    </Suspense>
  );
}
