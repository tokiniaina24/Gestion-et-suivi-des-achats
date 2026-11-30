"use client";

import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api/client";

type ErrorStateProps = {
  error: unknown;
  onRetry?: () => void;
};

function describe(error: unknown): { message: string; traceId?: string } {
  if (error instanceof ApiError) {
    return { message: error.message, traceId: error.traceId };
  }
  if (error instanceof Error) {
    return { message: "Impossible de contacter le serveur. Vérifiez votre connexion." };
  }
  return { message: "Une erreur inattendue est survenue." };
}

/** État d'erreur d'un écran : message traduit, référence technique, réessai. */
export function ErrorState({ error, onRetry }: ErrorStateProps) {
  const { message, traceId } = describe(error);

  return (
    <div className="flex flex-col items-center justify-center gap-2 rounded-lg border border-destructive/30 bg-destructive/5 px-6 py-10 text-center">
      <p className="text-sm font-medium text-destructive">Le chargement a échoué</p>
      <p className="max-w-md text-xs text-muted-foreground">{message}</p>
      {traceId ? <p className="font-mono text-[0.625rem] text-muted-foreground/70">réf. {traceId}</p> : null}
      {onRetry ? (
        <Button variant="outline" size="sm" className="mt-2" onClick={onRetry}>
          Réessayer
        </Button>
      ) : null}
    </div>
  );
}
