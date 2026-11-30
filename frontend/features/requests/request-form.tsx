"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Delete02Icon, PlusSignIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { useFieldArray, useForm } from "react-hook-form";
import { z } from "zod";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { Textarea } from "@/components/ui/textarea";
import { ApiError } from "@/lib/api/client";
import type { Category, OrganizationItem, RequestDetail, RequestPayload, ServiceItem } from "@/lib/api/resources";

const lineSchema = z.object({
  itemId: z.string().optional(),
  designation: z.string().min(1, "Désignation obligatoire").max(200),
  quantity: z.coerce.number().min(0.01, "Quantité > 0"),
  unit: z.string().min(1),
  characteristics: z.string().max(500).optional(),
  estimatedPrice: z.coerce.number().min(0).optional(),
});

const schema = z.object({
  subject: z.string().min(3, "Objet obligatoire").max(200),
  justification: z.string().min(20, "Au moins 20 caractères").max(4000),
  categoryId: z.string().optional(),
  agencyId: z.string().optional(),
  serviceId: z.string().optional(),
  priority: z.enum(["BASSE", "NORMALE", "HAUTE", "URGENTE"]),
  estimatedBudget: z.coerce.number().min(0, "Budget invalide"),
  lines: z.array(lineSchema).min(1, "Au moins une ligne"),
});

export type RequestFormValues = z.infer<typeof schema>;
type RequestFormInput = z.input<typeof schema>;

const UNITS = ["UNITE", "LOT", "CARTON", "METRE", "KG", "LITRE"];

type RequestFormProps = {
  initial?: RequestDetail;
  categories: Category[];
  agencies: OrganizationItem[];
  services: ServiceItem[];
  onSubmit: (values: RequestFormValues, options: { submit: boolean }) => Promise<void>;
};

export function RequestForm({ initial, categories, agencies, services, onSubmit }: RequestFormProps) {
  const {
    register,
    control,
    handleSubmit,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<RequestFormInput, unknown, RequestFormValues>({
    resolver: zodResolver(schema),
    defaultValues: initial
      ? {
          subject: initial.subject,
          justification: initial.justification,
          categoryId: initial.category?.id ?? "",
          agencyId: initial.agency?.id ?? "",
          serviceId: initial.service?.id ?? "",
          priority: initial.priority,
          estimatedBudget: initial.estimatedBudget,
          lines: initial.lines.map((line) => ({
            itemId: line.itemId ?? "",
            designation: line.designation,
            quantity: line.quantity,
            unit: line.unit,
            characteristics: line.characteristics ?? "",
            estimatedPrice: line.estimatedPrice ?? 0,
          })),
        }
      : {
          subject: "",
          justification: "",
          categoryId: "",
          agencyId: "",
          serviceId: "",
          priority: "NORMALE",
          estimatedBudget: 0,
          lines: [{ designation: "", quantity: 1, unit: "UNITE", characteristics: "", estimatedPrice: 0 }],
        },
  });

  const { fields, append, remove } = useFieldArray({ control, name: "lines" });
  // eslint-disable-next-line react-hooks/incompatible-library -- react-hook-form : `watch` non mémoïsable, formulaire de page non mémoïsé.
  const lines = watch("lines");
  const budget = watch("estimatedBudget");

  const linesTotal = (lines ?? []).reduce(
    (sum, line) => sum + Number(line.quantity || 0) * Number(line.estimatedPrice || 0),
    0,
  );

  const budgetTooLow = linesTotal > Number(budget || 0);

  return (
    <form
      onSubmit={handleSubmit((values) => onSubmit(values, { submit: false }))}
      className="flex flex-col gap-4"
      noValidate
    >
      <div className="rounded-lg border border-border bg-card p-4">
        <div className="grid gap-3 md:grid-cols-2">
          <div className="flex flex-col gap-1 md:col-span-2">
            <label htmlFor="subject" className="text-xs font-medium">
              Objet de la demande
            </label>
            <Input id="subject" placeholder="5 ordinateurs portables" {...register("subject")} />
            {errors.subject ? <p className="text-[0.6875rem] text-destructive">{errors.subject.message}</p> : null}
          </div>

          <div className="flex flex-col gap-1">
            <label htmlFor="categoryId" className="text-xs font-medium">
              Catégorie
            </label>
            <Select id="categoryId" {...register("categoryId")}>
              <option value="">—</option>
              {categories.map((category) => (
                <option key={category.id} value={category.id}>
                  {category.label}
                </option>
              ))}
            </Select>
          </div>

          <div className="flex flex-col gap-1">
            <label htmlFor="priority" className="text-xs font-medium">
              Priorité
            </label>
            <Select id="priority" {...register("priority")}>
              <option value="BASSE">Basse</option>
              <option value="NORMALE">Normale</option>
              <option value="HAUTE">Haute</option>
              <option value="URGENTE">Urgente</option>
            </Select>
          </div>

          <div className="flex flex-col gap-1">
            <label htmlFor="agencyId" className="text-xs font-medium">
              Agence
            </label>
            <Select id="agencyId" {...register("agencyId")}>
              <option value="">—</option>
              {agencies.map((agency) => (
                <option key={agency.id} value={agency.id}>
                  {agency.name}
                </option>
              ))}
            </Select>
          </div>

          <div className="flex flex-col gap-1">
            <label htmlFor="serviceId" className="text-xs font-medium">
              Service
            </label>
            <Select id="serviceId" {...register("serviceId")}>
              <option value="">—</option>
              {services.map((service) => (
                <option key={service.id} value={service.id}>
                  {service.name}
                </option>
              ))}
            </Select>
          </div>

          <div className="flex flex-col gap-1 md:col-span-2">
            <label htmlFor="justification" className="text-xs font-medium">
              Justification du besoin
            </label>
            <Textarea
              id="justification"
              rows={3}
              placeholder="Renouvellement des postes obsolètes du service informatique…"
              {...register("justification")}
            />
            {errors.justification ? (
              <p className="text-[0.6875rem] text-destructive">{errors.justification.message}</p>
            ) : null}
          </div>
        </div>
      </div>

      <div className="rounded-lg border border-border bg-card">
        <div className="flex items-center justify-between border-b border-border px-4 py-2.5">
          <p className="text-xs font-semibold">Lignes de la demande</p>
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => append({ designation: "", quantity: 1, unit: "UNITE", characteristics: "", estimatedPrice: 0 })}
          >
            <HugeiconsIcon icon={PlusSignIcon} className="size-3.5" />
            Ajouter une ligne
          </Button>
        </div>

        <div className="flex flex-col divide-y divide-border">
          {fields.map((field, index) => (
            <div key={field.id} className="grid gap-2 px-4 py-3 md:grid-cols-[1.6fr_0.6fr_0.6fr_1fr_0.9fr_auto] md:items-end">
              <div className="flex flex-col gap-1">
                <label htmlFor={`line-${index}-designation`} className="text-[0.625rem] text-muted-foreground">
                  Désignation
                </label>
                <Input
                  id={`line-${index}-designation`}
                  placeholder="Ordinateur portable Lenovo"
                  {...register(`lines.${index}.designation`)}
                />
                {errors.lines?.[index]?.designation ? (
                  <p className="text-[0.625rem] text-destructive">{errors.lines[index]?.designation?.message}</p>
                ) : null}
              </div>

              <div className="flex flex-col gap-1">
                <label htmlFor={`line-${index}-quantity`} className="text-[0.625rem] text-muted-foreground">
                  Quantité
                </label>
                <Input
                  id={`line-${index}-quantity`}
                  type="number"
                  step="0.01"
                  min="0"
                  {...register(`lines.${index}.quantity`, { valueAsNumber: true })}
                />
              </div>

              <div className="flex flex-col gap-1">
                <label htmlFor={`line-${index}-unit`} className="text-[0.625rem] text-muted-foreground">
                  Unité
                </label>
                <Select id={`line-${index}-unit`} {...register(`lines.${index}.unit`)}>
                  {UNITS.map((unit) => (
                    <option key={unit} value={unit}>
                      {unit}
                    </option>
                  ))}
                </Select>
              </div>

              <div className="flex flex-col gap-1">
                <label htmlFor={`line-${index}-characteristics`} className="text-[0.625rem] text-muted-foreground">
                  Caractéristiques
                </label>
                <Input
                  id={`line-${index}-characteristics`}
                  placeholder="i5 / 16 Go / 512 Go"
                  {...register(`lines.${index}.characteristics`)}
                />
              </div>

              <div className="flex flex-col gap-1">
                <label htmlFor={`line-${index}-price`} className="text-[0.625rem] text-muted-foreground">
                  Prix unitaire (Ar)
                </label>
                <Input
                  id={`line-${index}-price`}
                  type="number"
                  step="0.01"
                  min="0"
                  {...register(`lines.${index}.estimatedPrice`, { valueAsNumber: true })}
                />
              </div>

              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                aria-label="Supprimer la ligne"
                disabled={fields.length === 1}
                onClick={() => remove(index)}
              >
                <HugeiconsIcon icon={Delete02Icon} className="size-3.5" />
              </Button>
            </div>
          ))}
        </div>

        <div className="flex flex-wrap items-center justify-end gap-4 border-t border-border px-4 py-3">
          <div className="flex items-center gap-2">
            <label htmlFor="estimatedBudget" className="text-xs text-muted-foreground">
              Budget estimatif
            </label>
            <Input
              id="estimatedBudget"
              type="number"
              step="0.01"
              min="0"
              className="w-40 text-right"
              {...register("estimatedBudget", { valueAsNumber: true })}
            />
          </div>
          <div className="text-right">
            <p className="text-[0.625rem] text-muted-foreground">Total des lignes</p>
            <p className="text-sm font-semibold tabular-nums">{linesTotal.toLocaleString("fr-FR")} Ar</p>
          </div>
        </div>
      </div>

      {budgetTooLow ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-xs text-destructive">
          Le budget estimatif ({Number(budget || 0).toLocaleString("fr-FR")} Ar) est inférieur au total des lignes.
        </p>
      ) : null}

      {errors.lines?.message ? <p className="text-xs text-destructive">{errors.lines.message}</p> : null}

      <div className="flex flex-wrap justify-end gap-2">
        <Button type="submit" variant="outline" disabled={isSubmitting}>
          {isSubmitting ? "Enregistrement…" : "Enregistrer le brouillon"}
        </Button>
        <Button
          type="button"
          disabled={isSubmitting}
          onClick={handleSubmit((values) => onSubmit(values, { submit: true }))}
        >
          Enregistrer et soumettre
        </Button>
      </div>
    </form>
  );
}

/** Convertit les valeurs du formulaire en payload API (chaînes vides → null). */
export function toApiPayload(values: RequestFormValues): RequestPayload {
  return {
    subject: values.subject.trim(),
    justification: values.justification.trim(),
    categoryId: values.categoryId || null,
    agencyId: values.agencyId || null,
    serviceId: values.serviceId || null,
    priority: values.priority,
    estimatedBudget: values.estimatedBudget,
    lines: values.lines.map((line) => ({
      itemId: line.itemId || null,
      designation: line.designation.trim(),
      quantity: line.quantity,
      unit: line.unit,
      characteristics: line.characteristics?.trim() || undefined,
      estimatedPrice: line.estimatedPrice ?? 0,
    })),
  };
}

/** Message d'erreur API lisible (validation croisée comprise). */
export function formErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    return Object.values(error.fieldErrors)[0] ?? error.message;
  }
  return "Enregistrement impossible pour le moment.";
}
