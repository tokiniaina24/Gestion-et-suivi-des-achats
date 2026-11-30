"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { RequestForm, formErrorMessage, toApiPayload, type RequestFormValues } from "@/features/requests/request-form";
import {
  createRequest,
  listAgencies,
  listCategories,
  listServices,
  submitRequest,
} from "@/lib/api/resources";

export default function NewRequestPage() {
  const router = useRouter();
  const [error, setError] = useState<string | null>(null);

  const catalogQuery = useQuery({
    queryKey: ["request-form-references"],
    queryFn: async () => ({
      categories: await listCategories(true),
      agencies: await listAgencies(),
      services: await listServices(),
    }),
    staleTime: 5 * 60_000,
  });

  const createMutation = useMutation({
    mutationFn: async ({ values, submit }: { values: RequestFormValues; submit: boolean }) => {
      const created = await createRequest(toApiPayload(values));
      if (submit) {
        return submitRequest(created.id);
      }
      return created;
    },
    onSuccess: (request) => router.push(`/demandes/${request.id}`),
    onError: (err: Error) => setError(formErrorMessage(err)),
  });

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Nouvelle demande"
        description="Le brouillon est modifiable. Le numéro DA-AAAA-NNNNN n'est attribué qu'à la soumission."
      />

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-xs text-destructive">
          {error}
        </p>
      ) : null}

      {catalogQuery.isError ? (
        <ErrorState error={catalogQuery.error} onRetry={() => void catalogQuery.refetch()} />
      ) : catalogQuery.isPending ? (
        <div className="h-64 animate-pulse rounded-lg bg-muted" />
      ) : (
        <RequestForm
          categories={catalogQuery.data.categories}
          agencies={catalogQuery.data.agencies}
          services={catalogQuery.data.services}
          onSubmit={(values, options) => {
            setError(null);
            return createMutation.mutateAsync({ values, submit: options.submit }).then(() => undefined);
          }}
        />
      )}
    </div>
  );
}
