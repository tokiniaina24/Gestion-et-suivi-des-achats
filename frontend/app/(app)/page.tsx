"use client";

import { useQuery } from "@tanstack/react-query";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import Link from "next/link";
import { Suspense, useMemo, useState } from "react";
import { ErrorState } from "@/components/feedback/error-state";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/features/auth/auth-context";
import { listAgencies } from "@/lib/api/resources";
import {
  dashboardPending,
  dashboardSummary,
  purchasesByMonth,
  purchasesBySupplier,
} from "@/lib/api/resources";
import { formatCompactMoney, formatMoney, formatNumber } from "@/lib/format";

function Dashboard() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const { hasRole } = useAuth();

  const from = searchParams.get("from") ?? "";
  const to = searchParams.get("to") ?? "";
  const agencyId = searchParams.get("agency") ?? "";
  const [fromDraft, setFromDraft] = useState(from);
  const [toDraft, setToDraft] = useState(to);

  const update = (patch: Record<string, string | undefined>) => {
    const params = new URLSearchParams(searchParams.toString());
    Object.entries(patch).forEach(([key, value]) => {
      if (!value) params.delete(key);
      else params.set(key, value);
    });
    const query = params.toString();
    router.replace(query ? `${pathname}?${query}` : pathname);
  };

  const summaryQuery = useQuery({
    queryKey: ["dashboard", "summary", { from, to, agencyId }],
    queryFn: () => dashboardSummary({ from: from || undefined, to: to || undefined, agencyId: agencyId || undefined }),
  });

  const monthQuery = useQuery({
    queryKey: ["dashboard", "month", agencyId],
    queryFn: () => purchasesByMonth(6, agencyId || undefined),
  });

  const supplierQuery = useQuery({
    queryKey: ["dashboard", "supplier", agencyId],
    queryFn: () => purchasesBySupplier(5, agencyId || undefined),
  });

  const pendingQuery = useQuery({
    queryKey: ["dashboard", "pending", { from, to, agencyId }],
    queryFn: () => dashboardPending(),
  });

  const agenciesQuery = useQuery({
    queryKey: ["organization", "agencies"],
    queryFn: () => listAgencies(false),
    staleTime: 5 * 60_000,
    enabled: hasRole("ADMINISTRATEUR", "GESTIONNAIRE", "AUDITEUR"),
  });

  const summary = summaryQuery.data;
  const categories = summary?.byCategory ?? [];
  const maxCategory = Math.max(1, ...categories.map((entry) => entry.amount));
  const months = useMemo(() => monthQuery.data ?? [], [monthQuery.data]);
  const suppliers = supplierQuery.data ?? [];
  const maxSupplier = Math.max(1, ...suppliers.map((entry) => entry.amount));

  const chart = useMemo(() => {
    if (months.length === 0) return null;
    const max = Math.max(1, ...months.map((entry) => entry.amount));
    const width = 560;
    const height = 140;
    const step = months.length > 1 ? width / (months.length - 1) : width;
    const points = months.map((entry, index) => {
      const x = index * step;
      const y = height - (entry.amount / max) * (height - 16);
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    });
    return { points: points.join(" "), width, height, max, area: `0,${height} ${points.join(" ")} ${width},${height}` };
  }, [months]);

  if (summaryQuery.isError) {
    return <ErrorState error={summaryQuery.error} onRetry={() => void summaryQuery.refetch()} />;
  }

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div className="flex flex-col gap-1">
          <h1 className="text-lg font-semibold tracking-tight">Tableau de bord</h1>
          <p className="text-xs text-muted-foreground">
            Pilotage des achats — périmètre de votre rôle appliqué à chaque indicateur.
          </p>
        </div>
        <div className="flex flex-wrap items-end gap-2">
          <Input
            type="date"
            className="h-9 w-36"
            value={fromDraft}
            onChange={(event) => setFromDraft(event.target.value)}
            onBlur={() => update({ from: fromDraft })}
            aria-label="Du"
          />
          <span className="pb-2 text-xs text-muted-foreground">→</span>
          <Input
            type="date"
            className="h-9 w-36"
            value={toDraft}
            onChange={(event) => setToDraft(event.target.value)}
            onBlur={() => update({ to: toDraft })}
            aria-label="Au"
          />
          {agenciesQuery.data ? (
            <Select
              className="h-9 w-48"
              value={agencyId}
              onChange={(event) => update({ agency: event.target.value })}
              aria-label="Agence"
            >
              <option value="">Toutes les agences</option>
              {agenciesQuery.data.map((agency) => (
                <option key={agency.id} value={agency.id}>
                  {agency.name}
                </option>
              ))}
            </Select>
          ) : null}
          {from || to || agencyId ? (
            <Button variant="ghost" size="sm" onClick={() => router.replace(pathname)}>
              Réinitialiser
            </Button>
          ) : null}
        </div>
      </div>

      {!summary ? (
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {Array.from({ length: 8 }).map((_, index) => (
            <Skeleton key={index} className="h-24 w-full" />
          ))}
        </div>
      ) : (
        <>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Kpi label="Demandes" value={summary.requests.total} hint="sur la période" />
            <Kpi label="En attente" value={summary.requests.pending} hint="à valider" tone="warning" />
            <Kpi label="Validées" value={summary.requests.validated} hint="engagées" tone="success" />
            <Kpi label="Rejetées" value={summary.requests.rejected} hint="sur la période" tone="destructive" />
            <Kpi label="Commandes en cours" value={summary.orders.inProgress} hint="préparées à confirmées" />
            <Kpi label="Commandes livrées" value={summary.orders.delivered} hint="livrées ou clôturées" tone="success" />
            <Kpi
              label="Réceptions attendues"
              value={summary.receptionsPending}
              hint="commandes non soldées"
              tone="warning"
            />
            <Kpi
              label="Montant des achats"
              value={formatCompactMoney(summary.totalPurchases)}
              hint={formatMoney(summary.totalPurchases)}
            />
          </div>

          <div className="grid gap-4 lg:grid-cols-3">
            <Card className="lg:col-span-2">
              <CardHeader>
                <CardTitle>Achats des 6 derniers mois</CardTitle>
                <CardDescription>Montant commandé, hors commandes annulées.</CardDescription>
              </CardHeader>
              <CardContent>
                {chart ? (
                  <div className="flex flex-col gap-2">
                    <svg viewBox={`0 0 ${chart.width} ${chart.height + 20}`} className="w-full" role="img">
                      <polygon points={chart.area} fill="var(--foreground)" opacity="0.06" />
                      <polyline
                        points={chart.points}
                        fill="none"
                        stroke="var(--foreground)"
                        strokeWidth="2"
                        strokeLinejoin="round"
                      />
                      {months.map((entry, index) => {
                        const step = months.length > 1 ? chart.width / (months.length - 1) : chart.width;
                        const x = index * step;
                        const y = chart.height - (entry.amount / chart.max) * (chart.height - 16);
                        return <circle key={entry.month} cx={x} cy={y} r="3" fill="var(--foreground)" />;
                      })}
                    </svg>
                    <div className="flex justify-between text-[0.625rem] text-muted-foreground">
                      {months.map((entry) => (
                        <span key={entry.month}>{entry.month.slice(5)}</span>
                      ))}
                    </div>
                  </div>
                ) : (
                  <Skeleton className="h-40 w-full" />
                )}
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle>À traiter</CardTitle>
                <CardDescription>Ce qui attend une action de votre part.</CardDescription>
              </CardHeader>
              <CardContent className="flex flex-col gap-2 text-xs">
                <Link
                  href="/validations"
                  className="flex items-center justify-between rounded-md border border-border px-3 py-2 hover:bg-muted/50"
                >
                  <span>Demandes à valider</span>
                  <Badge variant={pendingQuery.data?.validations ? "warning" : "secondary"}>
                    {pendingQuery.data?.validations ?? 0}
                  </Badge>
                </Link>
                <Link
                  href="/commandes?status=ENVOYEE"
                  className="flex items-center justify-between rounded-md border border-border px-3 py-2 hover:bg-muted/50"
                >
                  <span>Réceptions attendues</span>
                  <Badge variant={pendingQuery.data?.receptions ? "warning" : "secondary"}>
                    {pendingQuery.data?.receptions ?? 0}
                  </Badge>
                </Link>
              </CardContent>
            </Card>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card>
              <CardHeader>
                <CardTitle>Achats par catégorie</CardTitle>
                <CardDescription>Montants commandés sur la période.</CardDescription>
              </CardHeader>
              <CardContent className="flex flex-col gap-2">
                {categories.length === 0 ? (
                  <p className="text-xs text-muted-foreground">Aucun achat sur la période.</p>
                ) : (
                  categories.map((category) => (
                    <div key={category.code} className="flex flex-col gap-1">
                      <div className="flex items-center justify-between text-xs">
                        <span className="font-medium">{category.label}</span>
                        <span className="tabular-nums text-muted-foreground">{formatMoney(category.amount)}</span>
                      </div>
                      <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
                        <div
                          className="h-full rounded-full bg-foreground/70"
                          style={{ width: `${Math.max(4, (category.amount / maxCategory) * 100)}%` }}
                        />
                      </div>
                    </div>
                  ))
                )}
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle>Top fournisseurs</CardTitle>
                <CardDescription>Montants commandés cumulés.</CardDescription>
              </CardHeader>
              <CardContent className="flex flex-col gap-2">
                {suppliers.length === 0 ? (
                  <p className="text-xs text-muted-foreground">Aucune commande enregistrée.</p>
                ) : (
                  suppliers.map((supplier) => (
                    <div key={supplier.supplier} className="flex flex-col gap-1">
                      <div className="flex items-center justify-between text-xs">
                        <span className="font-medium">{supplier.supplier}</span>
                        <span className="tabular-nums text-muted-foreground">{formatMoney(supplier.amount)}</span>
                      </div>
                      <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
                        <div
                          className="h-full rounded-full bg-foreground/70"
                          style={{ width: `${Math.max(4, (supplier.amount / maxSupplier) * 100)}%` }}
                        />
                      </div>
                    </div>
                  ))
                )}
              </CardContent>
            </Card>
          </div>
        </>
      )}
    </div>
  );
}

function Kpi({
  label,
  value,
  hint,
  tone,
}: {
  label: string;
  value: number | string;
  hint: string;
  tone?: "success" | "warning" | "destructive";
}) {
  const color =
    tone === "success"
      ? "text-emerald-600"
      : tone === "warning"
        ? "text-amber-600"
        : tone === "destructive"
          ? "text-destructive"
          : "text-foreground";
  return (
    <Card>
      <CardContent className="flex flex-col gap-1 p-4">
        <span className="text-[0.6875rem] uppercase tracking-wide text-muted-foreground">{label}</span>
        <span className={`text-xl font-semibold tabular-nums ${color}`}>
          {typeof value === "number" ? formatNumber(value) : value}
        </span>
        <span className="text-[0.625rem] text-muted-foreground">{hint}</span>
      </CardContent>
    </Card>
  );
}

export default function DashboardPage() {
  return (
    <Suspense
      fallback={
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {Array.from({ length: 8 }).map((_, index) => (
            <Skeleton key={index} className="h-24 w-full" />
          ))}
        </div>
      }
    >
      <Dashboard />
    </Suspense>
  );
}
