"use client";

import { useQuery } from "@tanstack/react-query";
import { CheckmarkCircle02Icon, CancelCircleIcon, FileEditIcon, SentIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { qk } from "@/lib/api/query-keys";
import { getTimeline } from "@/lib/api/resources";
import { formatDateTime } from "@/lib/format";

const ACTION_META: Record<string, { label: string; icon: typeof FileEditIcon; tone: string }> = {
  CREATE: { label: "Création du brouillon", icon: FileEditIcon, tone: "text-muted-foreground" },
  UPDATE: { label: "Modification du brouillon", icon: FileEditIcon, tone: "text-muted-foreground" },
  SUBMIT: { label: "Soumission", icon: SentIcon, tone: "text-sky-600" },
  APPROVE: { label: "Approbation", icon: CheckmarkCircle02Icon, tone: "text-emerald-600" },
  REJECT: { label: "Rejet", icon: CancelCircleIcon, tone: "text-destructive" },
  DELETE: { label: "Suppression", icon: CancelCircleIcon, tone: "text-destructive" },
  QUOTE_ADD: { label: "Ajout d'un devis", icon: FileEditIcon, tone: "text-sky-600" },
  QUOTE_UPDATE: { label: "Modification d'un devis", icon: FileEditIcon, tone: "text-muted-foreground" },
  QUOTE_DELETE: { label: "Suppression d'un devis", icon: CancelCircleIcon, tone: "text-destructive" },
  QUOTE_RETAIN: { label: "Fournisseur retenu", icon: CheckmarkCircle02Icon, tone: "text-emerald-600" },
  ORDER_CREATE: { label: "Commande créée", icon: SentIcon, tone: "text-sky-600" },
};

export function RequestTimeline({ requestId }: { requestId: string }) {
  const timelineQuery = useQuery({
    queryKey: qk.requests.timeline(requestId),
    queryFn: () => getTimeline(requestId),
  });

  const entries = timelineQuery.data ?? [];

  return (
    <Card>
      <CardHeader>
        <CardTitle>Historique</CardTitle>
      </CardHeader>
      <CardContent>
        {timelineQuery.isPending ? (
          <div className="flex flex-col gap-2">
            <Skeleton className="h-4 w-2/3" />
            <Skeleton className="h-4 w-1/2" />
          </div>
        ) : entries.length === 0 ? (
          <p className="text-xs text-muted-foreground">Aucun événement enregistré.</p>
        ) : (
          <ol className="relative flex flex-col gap-3 border-l border-border pl-4">
            {entries.map((entry) => {
              const meta = ACTION_META[entry.action] ?? {
                label: entry.action,
                icon: FileEditIcon,
                tone: "text-muted-foreground",
              };
              return (
                <li key={entry.id} className="relative">
                  <span className="absolute top-0.5 -left-[23px] grid size-4 place-items-center rounded-full border border-border bg-background">
                    <HugeiconsIcon icon={meta.icon} className={`size-2.5 ${meta.tone}`} />
                  </span>
                  <div className="flex flex-wrap items-baseline gap-x-2">
                    <p className="text-xs font-medium">{meta.label}</p>
                    <p className="text-[0.625rem] text-muted-foreground">{formatDateTime(entry.createdAt)}</p>
                  </div>
                  <p className="text-[0.6875rem] text-muted-foreground">
                    {entry.actorName}
                    {entry.statusAfter ? ` · ${entry.statusAfter.replaceAll("_", " ").toLowerCase()}` : ""}
                  </p>
                </li>
              );
            })}
          </ol>
        )}
      </CardContent>
    </Card>
  );
}
