"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ArrowLeft01Icon, CheckmarkCircle02Icon, Edit02Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { Suspense } from "react";
import { ErrorState } from "@/components/feedback/error-state";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { useAuth } from "@/features/auth/auth-context";
import { DocumentsPanel } from "@/features/documents/documents-panel";
import { QuotesPanel } from "@/features/quotes/quotes-panel";
import { RequestTimeline } from "@/features/requests/request-timeline";
import { qk } from "@/lib/api/query-keys";
import { getRequest, submitRequest } from "@/lib/api/resources";
import { formatDate, formatDateTime, formatMoney } from "@/lib/format";
import { priorities, statusOf } from "@/lib/status";

function RequestDetailContent() {
  const params = useParams<{ id: string }>();
  const router = useRouter();
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const requestQuery = useQuery({
    queryKey: qk.requests.detail(params.id),
    queryFn: () => getRequest(params.id),
  });

  const submitMutation = useMutation({
    mutationFn: () => submitRequest(params.id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: qk.requests.all });
      void requestQuery.refetch();
      void queryClient.invalidateQueries({ queryKey: qk.requests.timeline(params.id) });
    },
  });

  if (requestQuery.isPending) {
    return (
      <div className="flex flex-col gap-3">
        <Skeleton className="h-8 w-72" />
        <Skeleton className="h-24 w-full" />
        <Skeleton className="h-48 w-full" />
      </div>
    );
  }

  if (requestQuery.isError) {
    return (
      <div className="flex flex-col gap-3">
        <Button variant="ghost" size="sm" onClick={() => router.back()}>
          <HugeiconsIcon icon={ArrowLeft01Icon} className="size-3.5" />
          Retour
        </Button>
        <ErrorState error={requestQuery.error} onRetry={() => void requestQuery.refetch()} />
      </div>
    );
  }

  const request = requestQuery.data;
  const status = statusOf(request.status);
  const priority = priorities[request.priority];
  const isAuthor = user?.id === request.requester.id;
  const canEdit = request.status === "BROUILLON" && isAuthor;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex flex-col gap-1">
          <Link href="/demandes" className="inline-flex items-center gap-1 text-xs text-muted-foreground hover:text-foreground">
            <HugeiconsIcon icon={ArrowLeft01Icon} className="size-3" />
            Demandes
          </Link>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-lg font-semibold tracking-tight">{request.subject}</h1>
            <Badge variant={status.variant}>{status.label}</Badge>
            <Badge variant={priority.variant}>Priorité {priority.label.toLowerCase()}</Badge>
          </div>
          <p className="font-mono text-xs text-muted-foreground">
            {request.requestNumber ?? "Brouillon — numéro attribué à la soumission"}
          </p>
        </div>
        <div className="text-right">
          <p className="text-[0.6875rem] text-muted-foreground">Budget estimatif</p>
          <p className="text-base font-semibold tabular-nums">{formatMoney(request.estimatedBudget)}</p>
        </div>
      </div>

      {canEdit ? (
        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => router.push(`/demandes/${request.id}/modifier`)}>
            <HugeiconsIcon icon={Edit02Icon} className="size-3.5" />
            Modifier le brouillon
          </Button>
          <Button size="sm" disabled={submitMutation.isPending} onClick={() => submitMutation.mutate()}>
            <HugeiconsIcon icon={CheckmarkCircle02Icon} className="size-3.5" />
            {submitMutation.isPending ? "Soumission…" : "Soumettre pour validation"}
          </Button>
          {submitMutation.isError ? (
            <p className="text-xs text-destructive">La soumission a échoué : vérifiez la justification et le budget.</p>
          ) : null}
        </div>
      ) : null}

      <Card>
        <CardHeader>
          <CardTitle>Informations</CardTitle>
        </CardHeader>
        <CardContent className="grid gap-3 text-xs sm:grid-cols-2 lg:grid-cols-4">
          <div>
            <p className="text-muted-foreground">Demandeur</p>
            <p className="font-medium">
              {request.requester.firstName} {request.requester.lastName}
            </p>
          </div>
          <div>
            <p className="text-muted-foreground">Service / agence</p>
            <p className="font-medium">
              {request.service?.name ?? "—"} · {request.agency?.name ?? "—"}
            </p>
          </div>
          <div>
            <p className="text-muted-foreground">Catégorie</p>
            <p className="font-medium">{request.category?.name ?? "—"}</p>
          </div>
          <div>
            <p className="text-muted-foreground">Dates</p>
            <p className="font-medium">Créée le {formatDate(request.requestDate)}</p>
            {request.submittedAt ? (
              <p className="text-muted-foreground">Soumise le {formatDateTime(request.submittedAt)}</p>
            ) : null}
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Justification du besoin</CardTitle>
        </CardHeader>
        <CardContent>
          <p className="text-xs leading-relaxed text-muted-foreground">{request.justification}</p>
        </CardContent>
      </Card>

      <div className="overflow-hidden rounded-lg border border-border bg-card">
        <Table>
          <TableHeader>
            <TableRow className="hover:bg-transparent">
              <TableHead className="w-10">#</TableHead>
              <TableHead>Désignation</TableHead>
              <TableHead>Caractéristiques</TableHead>
              <TableHead className="text-right">Quantité</TableHead>
              <TableHead className="text-right">Prix estimé</TableHead>
              <TableHead className="text-right">Total</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {request.lines.map((line) => (
              <TableRow key={line.id}>
                <TableCell className="text-xs text-muted-foreground">{line.lineNo}</TableCell>
                <TableCell className="font-medium">{line.designation}</TableCell>
                <TableCell className="max-w-64 truncate text-xs text-muted-foreground">
                  {line.characteristics ?? "—"}
                </TableCell>
                <TableCell className="text-right text-xs tabular-nums">
                  {line.quantity} {line.unit.toLowerCase()}
                </TableCell>
                <TableCell className="text-right text-xs tabular-nums">
                  {line.estimatedPrice === null ? "—" : formatMoney(line.estimatedPrice)}
                </TableCell>
                <TableCell className="text-right text-xs tabular-nums">{formatMoney(line.estimatedTotal)}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
        <div className="flex items-center justify-end gap-6 border-t border-border px-4 py-2 text-xs">
          <span className="text-muted-foreground">Total des lignes</span>
          <span className="font-semibold tabular-nums">{formatMoney(request.linesTotal)}</span>
        </div>
      </div>

      {request.rejectionReason ? (
        <Card className="border-destructive/30">
          <CardHeader>
            <CardTitle className="text-destructive">Motif du rejet</CardTitle>
          </CardHeader>
          <CardContent>
            <p className="text-xs">{request.rejectionReason}</p>
          </CardContent>
        </Card>
      ) : null}

      {["VALIDEE", "CONSULTATION_FOURNISSEURS", "DEVIS_RECUS", "FOURNISSEUR_RETENU", "COMMANDE_PASSEE"].includes(
        request.status,
      ) ? (
        <QuotesPanel requestId={request.id} requestStatus={request.status} />
      ) : null}

      <DocumentsPanel entityType="DEMANDE" entityId={request.id} docType="DEMANDE" />

      <RequestTimeline requestId={request.id} />
    </div>
  );
}

export default function RequestDetailPage() {
  return (
    <Suspense
      fallback={
        <div className="flex flex-col gap-3">
          <Skeleton className="h-8 w-72" />
          <Skeleton className="h-24 w-full" />
          <Skeleton className="h-48 w-full" />
        </div>
      }
    >
      <RequestDetailContent />
    </Suspense>
  );
}
