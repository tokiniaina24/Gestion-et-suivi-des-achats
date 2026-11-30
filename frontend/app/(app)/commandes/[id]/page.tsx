"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import {
  ArrowLeft02Icon,
  CheckmarkCircle02Icon,
  Download04Icon,
  SentIcon,
} from "@hugeicons/core-free-icons";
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
import { SidePanel } from "@/components/ui/side-panel";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { Textarea } from "@/components/ui/textarea";
import { useAuth } from "@/features/auth/auth-context";
import { ApiError } from "@/lib/api/client";
import {
  cancelOrder,
  closeOrder,
  confirmOrder,
  downloadOrderDocument,
  downloadReceptionDocument,
  getOrder,
  sendOrder,
} from "@/lib/api/resources";
import { ReceptionForm } from "@/features/receptions/reception-form";
import { DocumentsPanel } from "@/features/documents/documents-panel";
import { formatDate, formatDateTime, formatMoney, unitLabel } from "@/lib/format";
import { orderStatusOf } from "@/lib/status";

export default function OrderDetailPage() {
  return (
    <Suspense
      fallback={
        <div className="flex flex-col gap-3">
          <Skeleton className="h-8 w-64" />
          <Skeleton className="h-40 w-full" />
          <Skeleton className="h-56 w-full" />
        </div>
      }
    >
      <OrderDetail />
    </Suspense>
  );
}

function OrderDetail() {
  const params = useParams<{ id: string }>();
  const orderId = params.id;
  const { hasRole } = useAuth();
  const queryClient = useQueryClient();
  const canManage = hasRole("GESTIONNAIRE", "ADMINISTRATEUR");

  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [cancelOpen, setCancelOpen] = useState(false);
  const [receptionOpen, setReceptionOpen] = useState(false);
  const [reason, setReason] = useState("");

  const orderQuery = useQuery({
    queryKey: ["orders", "detail", orderId],
    queryFn: () => getOrder(orderId),
  });

  const order = orderQuery.data;

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ["orders"] });
  };

  const transition = (action: "send" | "confirm" | "close") => {
    setError(null);
    const call = action === "send" ? sendOrder : action === "confirm" ? confirmOrder : closeOrder;
    return call(orderId).then((updated) => {
      setNotice(`${orderStatusOf(updated.status).label} — ${updated.orderNumber}`);
      refresh();
    });
  };

  const actionMutation = useMutation({
    mutationFn: transition,
    onError: (err: Error) => setError(err instanceof ApiError ? err.message : "Action impossible."),
  });

  const cancelMutation = useMutation({
    mutationFn: () => cancelOrder(orderId, reason),
    onSuccess: (updated) => {
      setCancelOpen(false);
      setNotice(`${updated.orderNumber} annulée.`);
      refresh();
    },
    onError: (err: Error) => setError(err instanceof ApiError ? err.message : "Annulation impossible."),
  });

  const downloadMutation = useMutation({
    mutationFn: () => (order ? downloadOrderDocument(order) : Promise.resolve()),
    onError: () => setError("Le bon de commande n'a pas pu être généré."),
  });

  const pvMutation = useMutation({
    mutationFn: (reception: { id: string; receptionNumber: string }) => downloadReceptionDocument(reception),
    onError: () => setError("Le procès-verbal n'a pas pu être généré."),
  });

  if (orderQuery.isError) {
    return <ErrorState error={orderQuery.error} onRetry={() => void orderQuery.refetch()} />;
  }

  if (orderQuery.isPending || !order) {
    return (
      <div className="flex flex-col gap-3">
        <Skeleton className="h-8 w-64" />
        <Skeleton className="h-40 w-full" />
        <Skeleton className="h-56 w-full" />
      </div>
    );
  }

  const status = orderStatusOf(order.status);
  const total = order.lines.reduce((sum, line) => sum + Number(line.lineAmount), 0);

  return (
    <div className="flex flex-col gap-4">
      <Link href="/commandes" className={buttonVariants({ variant: "ghost", size: "sm" }) + " w-fit"}>
        <HugeiconsIcon icon={ArrowLeft02Icon} className="size-3.5" />
        Commandes
      </Link>

      <PageHeader
        title={order.orderNumber}
        description={`${order.supplier.companyName} · demande ${order.requestNumber}`}
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <Badge variant={status.variant}>{status.label}</Badge>
            {canManage && order.status === "PREPAREE" ? (
              <Button size="sm" disabled={actionMutation.isPending} onClick={() => actionMutation.mutate("send")}>
                <HugeiconsIcon icon={SentIcon} className="size-3.5" />
                Envoyer au fournisseur
              </Button>
            ) : null}
            {canManage && order.status === "ENVOYEE" ? (
              <Button size="sm" disabled={actionMutation.isPending} onClick={() => actionMutation.mutate("confirm")}>
                <HugeiconsIcon icon={CheckmarkCircle02Icon} className="size-3.5" />
                Marquer confirmée
              </Button>
            ) : null}
            {canManage && order.status === "LIVREE" ? (
              <Button size="sm" disabled={actionMutation.isPending} onClick={() => actionMutation.mutate("close")}>
                <HugeiconsIcon icon={CheckmarkCircle02Icon} className="size-3.5" />
                Clôturer
              </Button>
            ) : null}
            {canManage && ["ENVOYEE", "CONFIRMEE", "LIVREE_PARTIELLEMENT"].includes(order.status) ? (
              <Button size="sm" onClick={() => setReceptionOpen(true)}>
                <HugeiconsIcon icon={Download04Icon} className="size-3.5" />
                Réceptionner
              </Button>
            ) : null}
            <Button
              variant="outline"
              size="sm"
              disabled={downloadMutation.isPending}
              onClick={() => downloadMutation.mutate()}
            >
              <HugeiconsIcon icon={Download04Icon} className="size-3.5" />
              Bon de commande (PDF)
            </Button>
            {canManage && (order.status === "PREPAREE" || order.status === "ENVOYEE") ? (
              <Button variant="destructive" size="sm" onClick={() => setCancelOpen(true)}>
                Annuler la commande
              </Button>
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
            <CardTitle>Lignes commandées</CardTitle>
            <CardDescription>{order.lines.length} ligne(s) — montants issus du devis retenu.</CardDescription>
          </CardHeader>
          <CardContent>
            <div className="overflow-hidden rounded-md border border-border">
              <Table>
                <TableHeader>
                  <TableRow className="hover:bg-transparent">
                    <TableHead className="w-10">#</TableHead>
                    <TableHead>Désignation</TableHead>
                    <TableHead className="text-right">Qté</TableHead>
                    <TableHead className="text-right">Reçu</TableHead>
                    <TableHead className="text-right">Prix unitaire</TableHead>
                    <TableHead className="text-right">Montant</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {order.lines.map((line) => (
                    <TableRow key={line.id}>
                      <TableCell className="text-xs text-muted-foreground">{line.lineNo}</TableCell>
                      <TableCell className="font-medium">{line.designation}</TableCell>
                      <TableCell className="text-right text-xs">
                        {Number(line.quantity)} {unitLabel(line.unit)}
                      </TableCell>
                      <TableCell className="text-right text-xs tabular-nums">
                        {line.receivedQuantity > 0 ? (
                          <span className={line.remainingQuantity === 0 ? "text-emerald-600" : "text-amber-600"}>
                            {line.receivedQuantity} / {Number(line.quantity)}
                          </span>
                        ) : (
                          <span className="text-muted-foreground">0</span>
                        )}
                      </TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoney(line.unitPrice)}</TableCell>
                      <TableCell className="text-right tabular-nums font-medium">
                        {formatMoney(line.lineAmount)}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
            <div className="mt-3 flex items-center justify-between border-t border-border pt-3 text-sm">
              <span className="text-muted-foreground">Total commande</span>
              <span className="tabular-nums font-semibold">{formatMoney(total)}</span>
            </div>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Suivi</CardTitle>
            <CardDescription>Références et jalons de la commande.</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-2 text-xs">
            <Row label="Fournisseur" value={order.supplier.companyName} />
            <Row
              label="Demande"
              value={
                <Link href={`/demandes/${order.requestId}`} className="font-mono hover:underline">
                  {order.requestNumber}
                </Link>
              }
            />
            <Row label="Date" value={formatDate(order.orderDate)} />
            <Row
              label="Livraison prévue"
              value={order.expectedDelivery ? formatDate(order.expectedDelivery) : "—"}
            />
            <Row label="Créée le" value={formatDateTime(order.createdAt)} />
            <Row
              label="Avancement"
              value={`${Math.round(Number(order.receiptProgress) * 100)} %`}
            />
            <div className="mt-1 h-1.5 w-full overflow-hidden rounded-full bg-muted">
              <div
                className="h-full rounded-full bg-emerald-500 transition-all"
                style={{ width: `${Math.min(100, Math.round(Number(order.receiptProgress) * 100))}%` }}
              />
            </div>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader>
          <CardTitle>Réceptions</CardTitle>
          <CardDescription>
            {order.receptions.length === 0
              ? "Aucune réception enregistrée : la commande est en attente de livraison."
              : `${order.receptions.length} réception(s) — chaque bon peut être téléchargé en procès-verbal.`}
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-2">
          {order.receptions.length === 0 ? (
            <p className="rounded-md border border-dashed border-border px-3 py-4 text-center text-xs text-muted-foreground">
              Enregistrez une réception dès la livraison, même partielle.
            </p>
          ) : (
            order.receptions.map((reception) => (
              <div
                key={reception.id}
                className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-border px-3 py-2 text-xs"
              >
                <div className="flex items-center gap-2">
                  <span className="font-mono">{reception.receptionNumber}</span>
                  <span className="text-muted-foreground">{formatDate(reception.date)}</span>
                  <Badge variant={reception.status === "COMPLETE" ? "success" : "info"}>
                    {reception.status === "COMPLETE" ? "Complète" : "Partielle"}
                  </Badge>
                </div>
                <Button
                  variant="ghost"
                  size="sm"
                  disabled={pvMutation.isPending}
                  onClick={() => pvMutation.mutate(reception)}
                >
                  <HugeiconsIcon icon={Download04Icon} className="size-3.5" />
                  Procès-verbal
                </Button>
              </div>
            ))
          )}
        </CardContent>
      </Card>

      <DocumentsPanel entityType="COMMANDE" entityId={order.id} docType="BON_COMMANDE" />

      <SidePanel
        open={receptionOpen}
        onClose={() => setReceptionOpen(false)}
        title="Enregistrer une réception"
        description="Les quantités restantes sont pré-remplies ; ajustez-les en cas de livraison partielle."
      >
        <ReceptionForm
          order={order}
          onDone={(message) => {
            setReceptionOpen(false);
            setNotice(message);
            refresh();
          }}
        />
      </SidePanel>

      <SidePanel
        open={cancelOpen}
        onClose={() => setCancelOpen(false)}
        title="Annuler la commande"
        description="Une commande ne peut être annulée qu'avant toute réception."
      >
        <div className="flex flex-col gap-3">
          <div className="flex flex-col gap-1">
            <label htmlFor="cancel-reason" className="text-xs font-medium">
              Motif
            </label>
            <Textarea
              id="cancel-reason"
              rows={3}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              placeholder="Fournisseur indisponible, erreur de saisie…"
            />
          </div>
          <Button
            variant="destructive"
            disabled={cancelMutation.isPending}
            onClick={() => cancelMutation.mutate()}
          >
            {cancelMutation.isPending ? "Annulation…" : "Confirmer l'annulation"}
          </Button>
        </div>
      </SidePanel>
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
