"use client";

import { useMutation, useQuery } from "@tanstack/react-query";
import { useParams, useRouter } from "next/navigation";
import { Suspense, useState } from "react";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Skeleton } from "@/components/ui/skeleton";
import { RequestForm, formErrorMessage, toApiPayload, type RequestFormValues } from "@/features/requests/request-form";
import { qk } from "@/lib/api/query-keys";
import {
  getRequest,
  listAgencies,
  listCategories,
  listServices,
  submitRequest,
  updateRequest,
} from "@/lib/api/resources";

function EditRequestView() {
  const params = useParams<{ id: string }>();
  const router = useRouter();
  const [error, setError] = useState<string | null>(null);

  const requestQuery = useQuery({
    queryKey: qk.requests.detail(params.id),
    queryFn: () => getRequest(params.id),
  });

  const catalogQuery = useQuery({
    queryKey: ["request-form-references"],
    queryFn: async () => ({
      categories: await listCategories(true),
      agencies: await listAgencies(),
      services: await listServices(),
    }),
    staleTime: 5 * 60_000,
  });

  const saveMutation = useMutation({
    mutationFn: async ({ values, submit }: { values: RequestFormValues; submit: boolean }) => {
      const updated = await updateRequest(params.id, toApiPayload(values));
      if (submit) {
        return submitRequest(updated.id);
      }
      return updated;
    },
    onSuccess: (request) => router.push(`/demandes/${request.id}`),
    onError: (err: Error) => setError(formErrorMessage(err)),
  });

  if (requestQuery.isPending || catalogQuery.isPending) {
    return (
      <div className="flex flex-col gap-3">
        <Skeleton className="h-8 w-64" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  if (requestQuery.isError) {
    return <ErrorState error={requestQuery.error} onRetry={() => void requestQuery.refetch()} />;
  }

  if (!catalogQuery.data) {
    return (
      <div className="flex flex-col gap-3">
        <Skeleton className="h-8 w-64" />
        <Skeleton className="h-40 w-full" />
      </div>
    );
  }

  const request = requestQuery.data;
  if (request.status !== "BROUILLON") {
    return (
      <div className="flex flex-col gap-3">
        <PageHeader title="Modification impossible" description="Seul un brouillon peut être modifié." />
        <p className="text-xs text-muted-foreground">
          Cette demande est au statut {request.status} : elle est figée et doit être suivie via sa validation.
        </p>
      </div>
    );
  }

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Modifier la demande"
        description={`Brouillon — ${request.subject}`}
      />

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-xs text-destructive">
          {error}
        </p>
      ) : null}

      <RequestForm
        initial={request}
        categories={catalogQuery.data.categories}
        agencies={catalogQuery.data.agencies}
        services={catalogQuery.data.services}
        onSubmit={(values, options) => {
          setError(null);
          return saveMutation.mutateAsync({ values, submit: options.submit }).then(() => undefined);
        }}
      />
    </div>
  );
}

export default function EditRequestPage() {
  return (
    <Suspense
      fallback={
        <div className="flex flex-col gap-3">
          <Skeleton className="h-8 w-64" />
          <Skeleton className="h-40 w-full" />
        </div>
      }
    >
      <EditRequestView />
    </Suspense>
  );
}
