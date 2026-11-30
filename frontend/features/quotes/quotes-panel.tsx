"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Add01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { useState } from "react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { SidePanel } from "@/components/ui/side-panel";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { Textarea } from "@/components/ui/textarea";
import { useAuth } from "@/features/auth/auth-context";
import { ApiError } from "@/lib/api/client";
import { qk } from "@/lib/api/query-keys";
import {
  createQuote,
  deleteQuote,
  listOrdersByRequest,
  listQuotes,
  listSuppliers,
  quoteComparison,
  retainQuote,
  type Quote,
  type QuoteComparison,
} from "@/lib/api/resources";
import { formatDate, formatMoney } from "@/lib/format";

type Panel =
  | { mode: "add" }
  | { mode: "retain"; quote: Quote }
  | null;

const quoteStatusLabels: Record<string, string> = {
  RECU: "Reçu",
  RETENU: "Retenu",
  ECARTE: "Écarté",
  EXPIRE: "Expiré",
};

const quoteStatusVariant: Record<string, "success" | "secondary" | "info" | "destructive"> = {
  RECU: "info",
  RETENU: "success",
  ECARTE: "secondary",
  EXPIRE: "destructive",
};

export function QuotesPanel({ requestId, requestStatus }: { requestId: string; requestStatus: string }) {
  const { hasRole } = useAuth();
  const queryClient = useQueryClient();
  const canManage = hasRole("GESTIONNAIRE", "ADMINISTRATEUR");
  const [panel, setPanel] = useState<Panel>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const editable = ["VALIDEE", "CONSULTATION_FOURNISSEURS", "DEVIS_RECUS"].includes(requestStatus);

  const quotesQuery = useQuery({
    queryKey: ["quotes", requestId],
    queryFn: () => listQuotes(requestId),
  });

  const comparisonQuery = useQuery<QuoteComparison>({
    queryKey: ["quotes", requestId, "comparison"],
    queryFn: () => quoteComparison(requestId),
    enabled: (quotesQuery.data?.length ?? 0) > 0,
  });

  const ordersQuery = useQuery({
    queryKey: ["orders", "request", requestId],
    queryFn: () => listOrdersByRequest(requestId),
    enabled: ["FOURNISSEUR_RETENU", "COMMANDE_PASSEE"].includes(requestStatus),
  });

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ["quotes", requestId] });
    void queryClient.invalidateQueries({ queryKey: ["orders"] });
    void queryClient.invalidateQueries({ queryKey: qk.requests.all });
    void queryClient.invalidateQueries({ queryKey: qk.requests.timeline(requestId) });
  };

  const removeMutation = useMutation({
    mutationFn: (id: string) => deleteQuote(id),
    onSuccess: refresh,
    onError: (err: Error) => setError(err.message),
  });

  const retainMutation = useMutation({
    mutationFn: (id: string) => retainQuote(id),
    onSuccess: (createdOrder) => {
      setPanel(null);
      setNotice(`Commande ${createdOrder.orderNumber} créée (${formatMoney(createdOrder.totalAmount)}).`);
      refresh();
    },
  });

  const quotes = quotesQuery.data ?? [];
  const comparison = comparisonQuery.data;
  const order = ordersQuery.data?.content?.[0];

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div>
            <CardTitle>Devis fournisseurs</CardTitle>
            <CardDescription>
              {comparison
                ? `Meilleur prix ${formatMoney(comparison.lowestAmount)} · délai le plus court ${comparison.shortestLeadTime ?? "—"} j`
                : "Saisissez les offres reçues pour comparer et retenir un fournisseur."}
            </CardDescription>
          </div>
          {canManage && editable ? (
            <Button size="sm" onClick={() => setPanel({ mode: "add" })}>
              <HugeiconsIcon icon={Add01Icon} className="size-3.5" />
              Ajouter un devis
            </Button>
          ) : null}
        </div>
      </CardHeader>

      <CardContent className="flex flex-col gap-3">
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

        {quotes.length === 0 ? (
          <p className="rounded-md border border-dashed border-border px-3 py-6 text-center text-xs text-muted-foreground">
            Aucun devis enregistré. Les devis ne peuvent être saisis qu&apos;après validation de la demande.
          </p>
        ) : (
          <div className="overflow-hidden rounded-md border border-border">
            <Table>
              <TableHeader>
                <TableRow className="hover:bg-transparent">
                  <TableHead>Fournisseur</TableHead>
                  <TableHead className="text-right">Montant</TableHead>
                  <TableHead className="text-right">Délai</TableHead>
                  <TableHead className="text-right">Écart au meilleur</TableHead>
                  <TableHead>Reçu le</TableHead>
                  <TableHead>Statut</TableHead>
                  <TableHead />
                </TableRow>
              </TableHeader>
              <TableBody>
                {quotes.map((quote) => {
                  const line = comparison?.quotes.find((candidate) => candidate.id === quote.id);
                  return (
                    <TableRow key={quote.id}>
                      <TableCell className="font-medium">{quote.supplier.companyName}</TableCell>
                      <TableCell className="text-right tabular-nums">{formatMoney(quote.amount)}</TableCell>
                      <TableCell className="text-right text-xs">{quote.leadTimeDays} j</TableCell>
                      <TableCell className="text-right text-xs">
                        {line && line.diffToLowest > 0 ? (
                          <span className="text-amber-600">+{formatMoney(line.diffToLowest)}</span>
                        ) : (
                          <span className="text-emerald-600">meilleur prix</span>
                        )}
                      </TableCell>
                      <TableCell className="text-xs">{formatDate(quote.receivedOn)}</TableCell>
                      <TableCell>
                        <Badge variant={quoteStatusVariant[quote.status]}>{quoteStatusLabels[quote.status]}</Badge>
                      </TableCell>
                      <TableCell>
                        {canManage && editable && quote.status === "RECU" ? (
                          <div className="flex justify-end gap-1">
                            <Button
                              variant="ghost"
                              size="sm"
                              onClick={() => {
                                setError(null);
                                setPanel({ mode: "retain", quote });
                              }}
                            >
                              Retenir
                            </Button>
                            <Button variant="ghost" size="sm" onClick={() => removeMutation.mutate(quote.id)}>
                              Supprimer
                            </Button>
                          </div>
                        ) : null}
                      </TableCell>
                    </TableRow>
                  );
                })}
              </TableBody>
            </Table>
          </div>
        )}

        {order ? (
          <div className="rounded-md border border-border bg-muted/30 p-3 text-xs">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <p className="font-mono text-[0.6875rem] text-muted-foreground">{order.orderNumber}</p>
                <p className="mt-0.5 font-medium">
                  Commande préparée chez {order.supplier.companyName} — {formatMoney(order.totalAmount)}
                </p>
                <p className="text-muted-foreground">
                  Livraison prévue le {order.expectedDelivery ? formatDate(order.expectedDelivery) : "—"} ·{" "}
                  {order.lines.length} ligne(s)
                </p>
              </div>
              <Badge variant="info">{order.status}</Badge>
            </div>
          </div>
        ) : null}
      </CardContent>

      <SidePanel
        open={panel !== null}
        onClose={() => setPanel(null)}
        title={panel?.mode === "retain" ? "Retenir ce devis" : "Ajouter un devis"}
        description={
          panel?.mode === "retain"
            ? "Le devis retenu devient la référence de la commande ; les autres offres sont écartées."
            : "Un seul devis par fournisseur et par demande."
        }
      >
        {panel?.mode === "add" ? (
          <AddQuoteForm
            requestId={requestId}
            onDone={(message) => {
              setPanel(null);
              setNotice(message);
              refresh();
            }}
          />
        ) : null}

        {panel?.mode === "retain" ? (
          <div className="flex flex-col gap-3">
            <div className="rounded-md border border-border bg-muted/30 p-3 text-xs">
              <p className="font-medium">{panel.quote.supplier.companyName}</p>
              <p className="mt-1">
                {formatMoney(panel.quote.amount)} · {panel.quote.leadTimeDays} jours
              </p>
              {panel.quote.comment ? <p className="mt-1 text-muted-foreground">{panel.quote.comment}</p> : null}
            </div>
            <Button
              disabled={retainMutation.isPending}
              onClick={() => retainMutation.mutate(panel.quote.id)}
            >
              {retainMutation.isPending ? "Création de la commande…" : "Confirmer et créer la commande"}
            </Button>
            {retainMutation.isError ? (
              <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
                {retainMutation.error instanceof ApiError
                  ? Object.values(retainMutation.error.fieldErrors)[0] ?? retainMutation.error.message
                  : "Sélection impossible."}
              </p>
            ) : null}
          </div>
        ) : null}
      </SidePanel>
    </Card>
  );
}

function AddQuoteForm({ requestId, onDone }: { requestId: string; onDone: (message: string) => void }) {
  const [supplierId, setSupplierId] = useState("");
  const [amount, setAmount] = useState("");
  const [leadTimeDays, setLeadTimeDays] = useState("15");
  const [comment, setComment] = useState("");
  const [error, setError] = useState<string | null>(null);

  const suppliersQuery = useQuery({
    queryKey: ["suppliers", "options"],
    queryFn: () => listSuppliers({ size: 100 }),
    staleTime: 5 * 60_000,
  });

  const mutation = useMutation({
    mutationFn: () =>
      createQuote(requestId, {
        supplierId,
        amount: Number(amount),
        leadTimeDays: Number(leadTimeDays),
        comment: comment || undefined,
      }),
    onSuccess: (quote) => onDone(`Devis de ${quote.supplier.companyName} enregistré.`),
    onError: (err: Error) =>
      setError(err instanceof ApiError ? Object.values(err.fieldErrors)[0] ?? err.message : err.message),
  });

  return (
    <form
      className="flex flex-col gap-3"
      onSubmit={(event) => {
        event.preventDefault();
        setError(null);
        mutation.mutate();
      }}
    >
      <div className="flex flex-col gap-1">
        <label htmlFor="quote-supplier" className="text-xs font-medium">
          Fournisseur
        </label>
        <Select id="quote-supplier" value={supplierId} onChange={(event) => setSupplierId(event.target.value)} required>
          <option value="">— choisir —</option>
          {(suppliersQuery.data?.content ?? []).map((supplier) => (
            <option key={supplier.id} value={supplier.id}>
              {supplier.companyName}
            </option>
          ))}
        </Select>
      </div>

      <div className="grid grid-cols-2 gap-2">
        <div className="flex flex-col gap-1">
          <label htmlFor="quote-amount" className="text-xs font-medium">
            Montant (Ar)
          </label>
          <Input
            id="quote-amount"
            type="number"
            min="0"
            step="0.01"
            value={amount}
            onChange={(event) => setAmount(event.target.value)}
            required
          />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor="quote-lead" className="text-xs font-medium">
            Délai (jours)
          </label>
          <Input
            id="quote-lead"
            type="number"
            min="0"
            value={leadTimeDays}
            onChange={(event) => setLeadTimeDays(event.target.value)}
          />
        </div>
      </div>

      <div className="flex flex-col gap-1">
        <label htmlFor="quote-comment" className="text-xs font-medium">
          Commentaire
        </label>
        <Textarea
          id="quote-comment"
          rows={3}
          value={comment}
          onChange={(event) => setComment(event.target.value)}
          placeholder="Offre conforme, garantie 2 ans…"
        />
        <p className="text-[0.625rem] text-muted-foreground">
          Un dépassement du budget estimatif doit être justifié ici.
        </p>
      </div>

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
          {error}
        </p>
      ) : null}

      <Button type="submit" disabled={mutation.isPending || !supplierId}>
        {mutation.isPending ? "Enregistrement…" : "Enregistrer le devis"}
      </Button>
    </form>
  );
}
