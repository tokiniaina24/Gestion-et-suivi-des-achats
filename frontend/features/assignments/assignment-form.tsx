"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { ApiError } from "@/lib/api/client";
import {
  createAssignment,
  directoryUsers,
  listAssignableLines,
  listServices,
} from "@/lib/api/resources";
import { unitLabel } from "@/lib/format";

const CONDITIONS = [
  ["NEUF", "Neuf"],
  ["BON", "Bon état"],
  ["ENDOMMAGE", "Endommagé"],
  ["DEFECTUEUX", "Défectueux"],
] as const;

/** Affectation d'une unité reçue : numéro d'inventaire proposé côté serveur. */
export function AssignmentForm({ onDone }: { onDone: (message: string) => void }) {
  const [receptionLineId, setReceptionLineId] = useState("");
  const [userId, setUserId] = useState("");
  const [serviceId, setServiceId] = useState("");
  const [inventoryNumber, setInventoryNumber] = useState("");
  const [condition, setCondition] = useState("NEUF");
  const [notes, setNotes] = useState("");
  const [error, setError] = useState<string | null>(null);

  const linesQuery = useQuery({
    queryKey: ["assignments", "assignable-lines"],
    queryFn: () => listAssignableLines(),
  });

  const usersQuery = useQuery({
    queryKey: ["directory", "users"],
    queryFn: () => directoryUsers(),
    staleTime: 5 * 60_000,
  });

  const servicesQuery = useQuery({
    queryKey: ["organization", "services"],
    queryFn: () => listServices(false),
    staleTime: 5 * 60_000,
  });

  const mutation = useMutation({
    mutationFn: () =>
      createAssignment({
        receptionLineId,
        userId: userId || undefined,
        serviceId: serviceId || undefined,
        inventoryNumber: inventoryNumber || undefined,
        condition,
        notes: notes || undefined,
      }),
    onSuccess: (assignment) =>
      onDone(`${assignment.inventoryNumber} inventorié — ${assignment.assetName}.`),
    onError: (err: Error) =>
      setError(err instanceof ApiError ? Object.values(err.fieldErrors)[0] ?? err.message : err.message),
  });

  const lines = linesQuery.data ?? [];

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
        <label htmlFor="assign-line" className="text-xs font-medium">
          Unité reçue à inventorier
        </label>
        <Select
          id="assign-line"
          value={receptionLineId}
          onChange={(event) => setReceptionLineId(event.target.value)}
          required
        >
          <option value="">— choisir —</option>
          {lines.map((line) => (
            <option key={line.receptionLineId} value={line.receptionLineId}>
              {line.orderNumber} · {line.designation} — restant {line.remaining} {unitLabel(line.unit)}
            </option>
          ))}
        </Select>
        {lines.length === 0 ? (
          <p className="text-[0.625rem] text-muted-foreground">
            Aucune unité affectable : réceptionnez d&apos;abord une commande livrée.
          </p>
        ) : null}
      </div>

      <div className="grid grid-cols-2 gap-2">
        <div className="flex flex-col gap-1">
          <label htmlFor="assign-user" className="text-xs font-medium">
            Détenteur
          </label>
          <Select id="assign-user" value={userId} onChange={(event) => setUserId(event.target.value)}>
            <option value="">— service seul —</option>
            {(usersQuery.data ?? []).map((user) => (
              <option key={user.id} value={user.id}>
                {user.lastName} {user.firstName}
              </option>
            ))}
          </Select>
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor="assign-service" className="text-xs font-medium">
            Service
          </label>
          <Select id="assign-service" value={serviceId} onChange={(event) => setServiceId(event.target.value)}>
            <option value="">— service du détenteur —</option>
            {(servicesQuery.data ?? []).map((service) => (
              <option key={service.id} value={service.id}>
                {service.name}
              </option>
            ))}
          </Select>
        </div>
      </div>

      <div className="grid grid-cols-2 gap-2">
        <div className="flex flex-col gap-1">
          <label htmlFor="assign-number" className="text-xs font-medium">
            N° d&apos;inventaire
          </label>
          <Input
            id="assign-number"
            value={inventoryNumber}
            onChange={(event) => setInventoryNumber(event.target.value)}
            placeholder="auto (INFO-2026-015)"
          />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor="assign-condition" className="text-xs font-medium">
            État
          </label>
          <Select id="assign-condition" value={condition} onChange={(event) => setCondition(event.target.value)}>
            {CONDITIONS.map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </Select>
        </div>
      </div>

      <div className="flex flex-col gap-1">
        <label htmlFor="assign-notes" className="text-xs font-medium">
          Observations
        </label>
        <Textarea
          id="assign-notes"
          rows={2}
          value={notes}
          onChange={(event) => setNotes(event.target.value)}
          placeholder="Remise contre décharge, accessoires fournis…"
        />
      </div>

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
          {error}
        </p>
      ) : null}

      <Button type="submit" disabled={mutation.isPending || !receptionLineId}>
        {mutation.isPending ? "Enregistrement…" : "Affecter le bien"}
      </Button>
    </form>
  );
}
