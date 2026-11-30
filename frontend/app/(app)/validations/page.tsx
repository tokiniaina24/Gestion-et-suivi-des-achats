"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { CheckmarkCircle02Icon, CancelCircleIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import Link from "next/link";
import { useState } from "react";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { SidePanel } from "@/components/ui/side-panel";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { approveRequest, listPendingApprovals, rejectRequest, type PendingApproval } from "@/lib/api/resources";
import { formatDateTime, formatMoney } from "@/lib/format";
import { priorities } from "@/lib/status";

type Decision = { mode: "approve" | "reject"; item: PendingApproval } | null;

export default function ValidationsPage() {
  const queryClient = useQueryClient();
  const [decision, setDecision] = useState<Decision>(null);
  const [comment, setComment] = useState("");
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const pendingQuery = useQuery({
    queryKey: ["approvals", "pending"],
    queryFn: listPendingApprovals,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ["approvals"] });
    void queryClient.invalidateQueries({ queryKey: ["requests"] });
  };

  const mutation = useMutation({
    mutationFn: async () => {
      if (!decision) throw new Error("Aucune décision");
      return decision.mode === "approve"
        ? approveRequest(decision.item.approvalId, comment || undefined)
        : rejectRequest(decision.item.approvalId, comment);
    },
    onSuccess: (request) => {
      setNotice(
        request.status === "VALIDEE"
          ? `Demande ${request.requestNumber} validée.`
          : `Demande ${request.requestNumber} rejetée.`,
      );
      setDecision(null);
      setComment("");
      invalidate();
    },
    onError: (err: Error) => setError(err.message),
  });

  const items = pendingQuery.data ?? [];

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Validations"
        description="Demandes de votre périmètre en attente de décision. Chaque décision est horodatée et journalisée."
      />

      {notice ? (
        <p className="rounded-md border border-border bg-muted/40 px-3 py-2 text-xs">{notice}</p>
      ) : null}

      {pendingQuery.isError ? (
        <ErrorState
          error={pendingQuery.error}
          onRetry={() => void pendingQuery.refetch()}
        />
      ) : pendingQuery.isPending ? (
        <div className="grid gap-3 md:grid-cols-2">
          <Skeleton className="h-40 w-full" />
          <Skeleton className="h-40 w-full" />
        </div>
      ) : items.length === 0 ? (
        <Card>
          <CardContent className="flex flex-col items-center gap-1 py-10 text-center">
            <HugeiconsIcon icon={CheckmarkCircle02Icon} className="size-6 text-emerald-600" />
            <p className="text-sm font-medium">Aucune demande en attente</p>
            <p className="text-xs text-muted-foreground">Votre file est vide : les nouvelles demandes apparaîtront ici.</p>
          </CardContent>
        </Card>
      ) : (
        <div className="grid gap-3 lg:grid-cols-2">
          {items.map((item) => (
            <Card key={item.approvalId}>
              <CardHeader>
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <CardTitle>{item.subject}</CardTitle>
                    <p className="mt-0.5 font-mono text-[0.6875rem] text-muted-foreground">{item.requestNumber}</p>
                  </div>
                  <div className="flex flex-col items-end gap-1">
                    <Badge variant="info">Niveau {item.level}</Badge>
                    <Badge variant={priorities[item.priority as keyof typeof priorities]?.variant ?? "secondary"}>
                      {priorities[item.priority as keyof typeof priorities]?.label ?? item.priority}
                    </Badge>
                  </div>
                </div>
              </CardHeader>
              <CardContent className="flex flex-col gap-2 text-xs">
                <div className="flex flex-wrap gap-x-4 gap-y-1 text-muted-foreground">
                  <span>{item.requesterName}</span>
                  <span>{item.serviceName ?? "—"}</span>
                  <span>{item.agencyName ?? "—"}</span>
                </div>
                <div className="flex items-center justify-between">
                  <div>
                    <p className="text-[0.625rem] text-muted-foreground">Budget estimatif</p>
                    <p className="font-semibold tabular-nums">{formatMoney(item.estimatedBudget)}</p>
                  </div>
                  <div className="text-right">
                    <p className="text-[0.625rem] text-muted-foreground">Soumise le</p>
                    <p>{formatDateTime(item.submittedAt)}</p>
                  </div>
                </div>
                <div className="mt-1 flex flex-wrap items-center gap-2">
                  <Link
                    href={`/demandes/${item.requestId}`}
                    className="text-xs text-muted-foreground underline-offset-4 hover:underline"
                  >
                    Voir la demande
                  </Link>
                  <div className="ml-auto flex gap-2">
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() => {
                        setError(null);
                        setComment("");
                        setDecision({ mode: "reject", item });
                      }}
                    >
                      <HugeiconsIcon icon={CancelCircleIcon} className="size-3.5" />
                      Rejeter
                    </Button>
                    <Button
                      size="sm"
                      onClick={() => {
                        setError(null);
                        setComment("");
                        setDecision({ mode: "approve", item });
                      }}
                    >
                      <HugeiconsIcon icon={CheckmarkCircle02Icon} className="size-3.5" />
                      Approuver
                    </Button>
                  </div>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      <SidePanel
        open={decision !== null}
        onClose={() => setDecision(null)}
        title={decision?.mode === "reject" ? "Rejeter la demande" : "Approuver la demande"}
        description={
          decision?.mode === "reject"
            ? "Le motif est obligatoire et sera visible par le demandeur."
            : "Un commentaire est facultatif ; il sera journalisé."
        }
      >
        {decision ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md border border-border bg-muted/30 p-3 text-xs">
              <p className="font-mono text-[0.6875rem] text-muted-foreground">{decision.item.requestNumber}</p>
              <p className="mt-1 font-medium">{decision.item.subject}</p>
              <p className="mt-1 text-muted-foreground">
                Niveau {decision.item.level} · {formatMoney(decision.item.estimatedBudget)}
              </p>
            </div>

            <div className="flex flex-col gap-1">
              <label htmlFor="comment" className="text-xs font-medium">
                {decision.mode === "reject" ? "Motif du rejet" : "Commentaire (facultatif)"}
              </label>
              <Textarea
                id="comment"
                rows={4}
                value={comment}
                onChange={(event) => setComment(event.target.value)}
                placeholder={
                  decision.mode === "reject"
                    ? "Budget insuffisant ce trimestre…"
                    : "Besoin justifié, conformité vérifiée…"
                }
              />
              {decision.mode === "reject" && comment.length > 0 && comment.trim().length < 10 ? (
                <p className="text-[0.6875rem] text-destructive">10 caractères minimum.</p>
              ) : null}
            </div>

            {error ? (
              <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
                {error}
              </p>
            ) : null}

            <Button
              disabled={
                mutation.isPending || (decision.mode === "reject" && comment.trim().length < 10)
              }
              onClick={() => mutation.mutate()}
            >
              {mutation.isPending
                ? "Enregistrement…"
                : decision.mode === "reject"
                  ? "Confirmer le rejet"
                  : "Confirmer l'approbation"}
            </Button>
          </div>
        ) : null}
      </SidePanel>
    </div>
  );
}
