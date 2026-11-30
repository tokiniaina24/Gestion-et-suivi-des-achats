"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft02Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { Suspense, useState } from "react";
import type { ReactNode } from "react";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button, buttonVariants } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Select } from "@/components/ui/select";
import { SidePanel } from "@/components/ui/side-panel";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { useAuth } from "@/features/auth/auth-context";
import { ApiError } from "@/lib/api/client";
import {
  directoryUsers,
  getAssignment,
  listServices,
  reassignAssignment,
  revokeAssignment,
} from "@/lib/api/resources";
import { formatDate } from "@/lib/format";
import { assignmentStatusOf, conditionOf } from "@/lib/status";

export default function AssetPage() {
  return (
    <Suspense fallback={<AssetSkeleton />}>
      <AssetDetail />
    </Suspense>
  );
}

function AssetSkeleton() {
  return (
    <div className="flex flex-col gap-3">
      <Skeleton className="h-8 w-64" />
      <Skeleton className="h-40 w-full" />
      <Skeleton className="h-56 w-full" />
    </div>
  );
}

function AssetDetail() {
  const params = useParams<{ id: string }>();
  const assignmentId = params.id;
  const { hasRole } = useAuth();
  const canManage = hasRole("GESTIONNAIRE", "ADMINISTRATEUR");
  const queryClient = useQueryClient();

  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [revokeOpen, setRevokeOpen] = useState(false);
  const [reassignOpen, setReassignOpen] = useState(false);
  const [reason, setReason] = useState("");
  const [holderId, setHolderId] = useState("");
  const [serviceId, setServiceId] = useState("");

  const detailQuery = useQuery({
    queryKey: ["assignments", "detail", assignmentId],
    queryFn: () => getAssignment(assignmentId),
  });

  const usersQuery = useQuery({
    queryKey: ["directory", "users"],
    queryFn: () => directoryUsers(),
    staleTime: 5 * 60_000,
    enabled: reassignOpen,
  });

  const servicesQuery = useQuery({
    queryKey: ["organization", "services"],
    queryFn: () => listServices(false),
    staleTime: 5 * 60_000,
    enabled: reassignOpen,
  });

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ["assignments"] });
  };

  const revokeMutation = useMutation({
    mutationFn: () => revokeAssignment(assignmentId, reason),
    onSuccess: (assignment) => {
      setRevokeOpen(false);
      setNotice(`${assignment.inventoryNumber} révoqué.`);
      refresh();
    },
    onError: (err: Error) => setError(err instanceof ApiError ? err.message : "Révocation impossible."),
  });

  const reassignMutation = useMutation({
    mutationFn: () => reassignAssignment(assignmentId, { userId: holderId || undefined, serviceId: serviceId || undefined }),
    onSuccess: (assignment) => {
      setReassignOpen(false);
      setNotice(`${assignment.inventoryNumber} réaffecté.`);
      refresh();
    },
    onError: (err: Error) => setError(err instanceof ApiError ? err.message : "Réaffectation impossible."),
  });

  if (detailQuery.isError) {
    return <ErrorState error={detailQuery.error} onRetry={() => void detailQuery.refetch()} />;
  }
  if (detailQuery.isPending || !detailQuery.data) {
    return <AssetSkeleton />;
  }

  const { assignment, lifecycle } = detailQuery.data;
  const status = assignmentStatusOf(assignment.status);
  const condition = conditionOf(assignment.condition);
  const isActive = assignment.status === "ACTIVE";

  return (
    <div className="flex flex-col gap-4">
      <Link href="/parc" className={buttonVariants({ variant: "ghost", size: "sm" }) + " w-fit"}>
        <HugeiconsIcon icon={ArrowLeft02Icon} className="size-3.5" />
        Parc
      </Link>

      <PageHeader
        title={assignment.inventoryNumber}
        description={`${assignment.assetName} · ${assignment.service?.name ?? "service non précisé"}`}
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <Badge variant={status.variant}>{status.label}</Badge>
            {canManage && isActive ? (
              <>
                <Button size="sm" variant="outline" onClick={() => setReassignOpen(true)}>
                  Réaffecter
                </Button>
                <Button size="sm" variant="destructive" onClick={() => setRevokeOpen(true)}>
                  Révoquer
                </Button>
              </>
            ) : null}
          </div>
        }
      />

      {notice ? (
        <p className="rounded-md border border-emerald-500/30 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-700 dark:text-emerald-400">
          {notice}
        </p>
      ) : null}
      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-xs text-destructive">
          {error}
        </p>
      ) : null}

      <div className="grid gap-4 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader>
            <CardTitle>Cycle de vie du bien</CardTitle>
            <CardDescription>De la demande initiale aux affectations successives.</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-3 text-xs">
            <Step
              title="Demande"
              reference={lifecycle.requestNumber}
              detail={`${lifecycle.requestStatus} · ${formatDate(lifecycle.requestDate)}`}
            />
            <Step
              title="Commande"
              reference={lifecycle.orderNumber}
              detail={`${lifecycle.orderStatus} · ${formatDate(lifecycle.orderDate)}`}
            />
            <Step
              title="Réception"
              reference={lifecycle.receptionNumber ?? "—"}
              detail={lifecycle.receptionDate ? formatDate(lifecycle.receptionDate) : "—"}
            />

            <div className="mt-2 border-t border-border pt-3">
              <p className="mb-2 text-[0.6875rem] font-medium uppercase tracking-wide text-muted-foreground">
                Affectations ({lifecycle.history.length})
              </p>
              <div className="flex flex-col gap-2">
                {lifecycle.history.map((entry) => {
                  const info = assignmentStatusOf(entry.status);
                  return (
                    <div
                      key={entry.id}
                      className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-border px-3 py-2"
                    >
                      <div>
                        <p className="font-medium">{entry.holder?.name ?? "Affectation de service"}</p>
                        <p className="text-[0.6875rem] text-muted-foreground">
                          {entry.service?.name ?? "—"} · {formatDate(entry.assignedOn)}
                          {entry.releasedOn ? ` → ${formatDate(entry.releasedOn)}` : ""}
                        </p>
                      </div>
                      <Badge variant={info.variant}>{info.label}</Badge>
                    </div>
                  );
                })}
              </div>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Fiche</CardTitle>
            <CardDescription>Détenteur et localisation.</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-2 text-xs">
            <Row label="Détenteur" value={assignment.holder?.name ?? "—"} />
            <Row label="Service" value={assignment.service?.name ?? "—"} />
            <Row label="Agence" value={assignment.agency?.name ?? "—"} />
            <Row label="Catégorie" value={assignment.categoryCode ?? "—"} />
            <Row
              label="État"
              value={<Badge variant={condition.variant}>{condition.label}</Badge>}
            />
            <Row label="Affecté le" value={formatDate(assignment.assignedOn)} />
            <Row label="Par" value={assignment.assignedBy} />
            {assignment.notes ? <Row label="Notes" value={assignment.notes} /> : null}
          </CardContent>
        </Card>
      </div>

      <SidePanel
        open={revokeOpen}
        onClose={() => setRevokeOpen(false)}
        title="Révoquer l'affectation"
        description="Le bien reste dans le parc, sans détenteur actif."
      >
        <div className="flex flex-col gap-3">
          <div className="flex flex-col gap-1">
            <label htmlFor="revoke-reason" className="text-xs font-medium">
              Motif
            </label>
            <Textarea
              id="revoke-reason"
              rows={3}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              placeholder="Retour au magasin, mutation de l'agent…"
            />
          </div>
          <Button variant="destructive" disabled={revokeMutation.isPending} onClick={() => revokeMutation.mutate()}>
            {revokeMutation.isPending ? "Révocation…" : "Confirmer la révocation"}
          </Button>
        </div>
      </SidePanel>

      <SidePanel
        open={reassignOpen}
        onClose={() => setReassignOpen(false)}
        title="Réaffecter le bien"
        description="L'affectation en cours est clôturée, une nouvelle est créée avec le même numéro d'inventaire."
      >
        <div className="flex flex-col gap-3">
          <div className="flex flex-col gap-1">
            <label htmlFor="reassign-user" className="text-xs font-medium">
              Nouveau détenteur
            </label>
            <Select
              id="reassign-user"
              value={holderId}
              onChange={(event) => setHolderId(event.target.value)}
            >
              <option value="">— service seul —</option>
              {(usersQuery.data ?? []).map((user) => (
                <option key={user.id} value={user.id}>
                  {user.lastName} {user.firstName}
                </option>
              ))}
            </Select>
          </div>
          <div className="flex flex-col gap-1">
            <label htmlFor="reassign-service" className="text-xs font-medium">
              Service (optionnel)
            </label>
            <Select
              id="reassign-service"
              value={serviceId}
              onChange={(event) => setServiceId(event.target.value)}
            >
              <option value="">— service du détenteur —</option>
              {(servicesQuery.data ?? []).map((service) => (
                <option key={service.id} value={service.id}>
                  {service.name}
                </option>
              ))}
            </Select>
          </div>
          <Button disabled={reassignMutation.isPending} onClick={() => reassignMutation.mutate()}>
            {reassignMutation.isPending ? "Réaffectation…" : "Confirmer la réaffectation"}
          </Button>
        </div>
      </SidePanel>
    </div>
  );
}

function Step({ title, reference, detail }: { title: string; reference: string; detail: string }) {
  return (
    <div className="flex items-center justify-between gap-3 rounded-md border border-border px-3 py-2">
      <div>
        <p className="font-medium">{title}</p>
        <p className="font-mono text-[0.6875rem] text-muted-foreground">{reference}</p>
      </div>
      <span className="text-right text-[0.6875rem] text-muted-foreground">{detail}</span>
    </div>
  );
}

function Row({ label, value }: { label: string; value: ReactNode }) {
  return (
    <div className="flex items-center justify-between gap-3 border-b border-border/60 pb-1.5 last:border-0">
      <span className="text-muted-foreground">{label}</span>
      <span className="text-right font-medium">{value}</span>
    </div>
  );
}
