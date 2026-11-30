"use client";

import { useMutation } from "@tanstack/react-query";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { Textarea } from "@/components/ui/textarea";
import { ApiError } from "@/lib/api/client";
import { createReception, type Order } from "@/lib/api/resources";
import { formatMoney, unitLabel } from "@/lib/format";

const CONDITIONS = [
  ["NEUF", "Neuf"],
  ["BON", "Bon état"],
  ["ENDOMMAGE", "Endommagé"],
  ["DEFECTUEUX", "Défectueux"],
] as const;

type LineState = { quantity: string; condition: string; observations: string };

/** Réception partielle ou complète : lignes pré-remplies avec le restant (FR-P1…FR-P5). */
export function ReceptionForm({ order, onDone }: { order: Order; onDone: (message: string) => void }) {
  const today = new Date().toISOString().slice(0, 10);
  const [date, setDate] = useState(today);
  const [deliveryNoteNo, setDeliveryNoteNo] = useState("");
  const [observations, setObservations] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [lines, setLines] = useState<Record<string, LineState>>(() =>
    Object.fromEntries(
      order.lines.map((line) => [
        line.id,
        {
          quantity: String(line.remainingQuantity ?? 0),
          condition: "NEUF",
          observations: "",
        },
      ]),
    ),
  );

  const update = (lineId: string, patch: Partial<LineState>) =>
    setLines((current) => ({ ...current, [lineId]: { ...current[lineId], ...patch } }));

  const mutation = useMutation({
    mutationFn: () =>
      createReception(order.id, {
        receptionDate: date,
        deliveryNoteNo: deliveryNoteNo || undefined,
        observations: observations || undefined,
        lines: Object.entries(lines)
          .filter(([, state]) => Number(state.quantity) > 0)
          .map(([orderLineId, state]) => ({
            orderLineId,
            quantityReceived: Number(state.quantity),
            condition: state.condition,
            observations: state.observations || undefined,
          })),
      }),
    onSuccess: (reception) => onDone(`${reception.receptionNumber} enregistrée — ${reception.status.toLowerCase()}.`),
    onError: (err: Error) => {
      if (err instanceof ApiError) {
        const first = Object.values(err.fieldErrors)[0];
        setError(first ?? err.message);
      } else {
        setError("La réception n'a pas pu être enregistrée.");
      }
    },
  });

  const totalSelected = Object.values(lines).reduce((sum, state) => sum + (Number(state.quantity) || 0), 0);

  return (
    <form
      className="flex flex-col gap-3"
      onSubmit={(event) => {
        event.preventDefault();
        setError(null);
        mutation.mutate();
      }}
    >
      <div className="grid grid-cols-2 gap-2">
        <div className="flex flex-col gap-1">
          <label htmlFor="reception-date" className="text-xs font-medium">
            Date de réception
          </label>
          <Input id="reception-date" type="date" value={date} onChange={(event) => setDate(event.target.value)} required />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor="reception-bl" className="text-xs font-medium">
            Bon de livraison
          </label>
          <Input
            id="reception-bl"
            value={deliveryNoteNo}
            onChange={(event) => setDeliveryNoteNo(event.target.value)}
            placeholder="BL-2026-0456"
          />
        </div>
      </div>

      <div className="overflow-hidden rounded-md border border-border">
        <Table>
          <TableHeader>
            <TableRow className="hover:bg-transparent">
              <TableHead>Désignation</TableHead>
              <TableHead className="text-right">Restant</TableHead>
              <TableHead className="w-24 text-right">Reçu</TableHead>
              <TableHead className="w-32">État</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {order.lines.map((line) => (
              <TableRow key={line.id}>
                <TableCell>
                  <span className="text-xs font-medium">{line.designation}</span>
                  <span className="block text-[0.625rem] text-muted-foreground">
                    {formatMoney(line.unitPrice)} / {unitLabel(line.unit)}
                  </span>
                </TableCell>
                <TableCell className="text-right text-xs tabular-nums">
                  {line.remainingQuantity} {unitLabel(line.unit)}
                </TableCell>
                <TableCell>
                  <Input
                    type="number"
                    min="0"
                    step="0.01"
                    max={line.remainingQuantity}
                    className="h-8 text-right"
                    value={lines[line.id]?.quantity ?? "0"}
                    onChange={(event) => update(line.id, { quantity: event.target.value })}
                    aria-label={`Quantité reçue — ${line.designation}`}
                  />
                </TableCell>
                <TableCell>
                  <Select
                    className="h-8"
                    value={lines[line.id]?.condition ?? "NEUF"}
                    onChange={(event) => update(line.id, { condition: event.target.value })}
                    aria-label={`État — ${line.designation}`}
                  >
                    {CONDITIONS.map(([value, label]) => (
                      <option key={value} value={value}>
                        {label}
                      </option>
                    ))}
                  </Select>
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>

      <div className="flex flex-col gap-1">
        <label htmlFor="reception-observations" className="text-xs font-medium">
          Observations
        </label>
        <Textarea
          id="reception-observations"
          rows={2}
          value={observations}
          onChange={(event) => setObservations(event.target.value)}
          placeholder="Livraison partielle, réserve sur l'emballage…"
        />
      </div>

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
          {error}
        </p>
      ) : null}

      <Button type="submit" disabled={mutation.isPending || totalSelected <= 0}>
        {mutation.isPending ? "Enregistrement…" : `Enregistrer la réception (${totalSelected})`}
      </Button>
    </form>
  );
}
