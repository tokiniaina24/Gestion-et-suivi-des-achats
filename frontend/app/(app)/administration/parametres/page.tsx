"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { qk } from "@/lib/api/query-keys";
import { listSettings, updateSetting, type Setting } from "@/lib/api/resources";
import { formatDateTime, formatMoney } from "@/lib/format";

const SECTIONS: { key: string; title: string; description: string }[] = [
  {
    key: "WORKFLOW",
    title: "Workflow de validation",
    description:
      "Le seuil détermine le nombre de validations exigées. Il est lu à chaque soumission : aucun redémarrage n'est nécessaire.",
  },
  {
    key: "NOTIFICATIONS",
    title: "Notifications",
    description: "Interrupteur global des alertes in-app : le désactiver suspend l'émission sans effacer l'historique.",
  },
  {
    key: "DOCUMENTS",
    title: "Documents",
    description: "Contraintes appliquées aux pièces jointes des demandes, commandes, devis et réceptions.",
  },
];

export default function SettingsPage() {
  const queryClient = useQueryClient();
  const [error, setError] = useState<string | null>(null);

  const settingsQuery = useQuery({
    queryKey: qk.settings.all,
    queryFn: listSettings,
  });

  const save = useMutation({
    mutationFn: ({ key, value }: { key: string; value: string }) => updateSetting(key, value),
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: qk.settings.all });
    },
    onError: (err: Error) => setError(err.message),
  });

  const settings = settingsQuery.data ?? [];
  const threshold = Number(settings.find((item) => item.key === "workflow.single_level_max_amount")?.value ?? 5_000_000);
  const levels = Number(settings.find((item) => item.key === "workflow.levels_above_threshold")?.value ?? 2);

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Paramètres"
        description="Réglages transverses de l'application. Toute modification prend effet immédiatement et reste attribuée à son auteur."
      />

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-xs text-destructive">
          {error}
        </p>
      ) : null}

      {settingsQuery.isError ? (
        <ErrorState error={settingsQuery.error} onRetry={() => void settingsQuery.refetch()} />
      ) : (
        <div className="flex flex-col gap-4">
          {SECTIONS.map((section) => {
            const rows = settings.filter((item) => item.category === section.key);
            if (rows.length === 0) return null;

            return (
              <section key={section.key} className="rounded-lg border border-border bg-card">
                <header className="border-b border-border px-4 py-3">
                  <h2 className="text-sm font-semibold">{section.title}</h2>
                  <p className="mt-1 text-xs text-muted-foreground">{section.description}</p>
                </header>

                {section.key === "WORKFLOW" ? (
                  <div className="border-b border-border bg-muted/40 px-4 py-3 text-xs">
                    Jusqu&apos;à <span className="font-semibold">{formatMoney(threshold)}</span> : une validation.
                    Au-delà :{" "}
                    <span className="font-semibold">
                      {levels === 1 ? "une validation" : `${levels} validations`}
                    </span>{" "}
                    par des approbateurs distincts.
                  </div>
                ) : null}

                <ul className="divide-y divide-border">
                  {rows.map((setting) => (
                    <SettingRow
                      key={setting.key}
                      setting={setting}
                      pending={save.isPending && save.variables?.key === setting.key}
                      onSave={(value) => save.mutate({ key: setting.key, value })}
                    />
                  ))}
                </ul>
              </section>
            );
          })}

          {settingsQuery.isPending ? <p className="text-xs text-muted-foreground">Chargement des paramètres…</p> : null}
        </div>
      )}
    </div>
  );
}

function SettingRow({
  setting,
  pending,
  onSave,
}: {
  setting: Setting;
  pending: boolean;
  onSave: (value: string) => void;
}) {
  const [draft, setDraft] = useState(setting.value);
  const dirty = draft.trim() !== setting.value;

  useEffect(() => {
    setDraft(setting.value);
  }, [setting.value]);

  return (
    <li className="flex flex-wrap items-start justify-between gap-4 px-4 py-4">
      <div className="min-w-64 flex-1">
        <p className="text-sm font-medium">{setting.label}</p>
        {setting.description ? (
          <p className="mt-0.5 max-w-xl text-xs text-muted-foreground">{setting.description}</p>
        ) : null}
        <p className="mt-1 text-[0.6875rem] text-muted-foreground">
          {setting.updatedAt
            ? `Dernière modification le ${formatDateTime(setting.updatedAt)}${setting.updatedBy ? ` par ${setting.updatedBy}` : ""}`
            : "Valeur par défaut"}
        </p>
      </div>

      <div className="flex items-center gap-2">
        {setting.type === "BOOLEAN" ? (
          <label className="flex cursor-pointer items-center gap-2 text-xs">
            <input
              type="checkbox"
              className="size-4 accent-primary"
              checked={draft === "true"}
              disabled={pending}
              onChange={(event) => {
                const next = event.target.checked ? "true" : "false";
                setDraft(next);
                onSave(next);
              }}
            />
            {draft === "true" ? "Activées" : "Désactivées"}
          </label>
        ) : (
          <>
            <label htmlFor={`setting-${setting.key}`} className="sr-only">
              {setting.label}
            </label>
            <Input
              id={`setting-${setting.key}`}
              type="number"
              min={0}
              step={setting.key === "workflow.single_level_max_amount" ? 100_000 : 1}
              value={draft}
              disabled={pending}
              className="w-40 text-right font-mono"
              onChange={(event) => setDraft(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === "Enter" && dirty) {
                  event.preventDefault();
                  onSave(draft);
                }
              }}
            />
            <span className="w-8 text-xs text-muted-foreground">
              {setting.category === "DOCUMENTS" ? "Mo" : setting.key === "workflow.single_level_max_amount" ? "Ar" : ""}
            </span>
            <Button size="sm" variant={dirty ? "default" : "outline"} disabled={!dirty || pending} onClick={() => onSave(draft)}>
              {pending ? "…" : dirty ? "Enregistrer" : "À jour"}
            </Button>
          </>
        )}
      </div>
    </li>
  );
}
