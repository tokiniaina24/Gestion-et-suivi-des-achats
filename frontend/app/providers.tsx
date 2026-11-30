"use client";

import { AuthProvider } from "@/features/auth/auth-context";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useState, type ReactNode } from "react";

/**
 * Fournisseurs globaux. Les options par défaut suivent le document 06 §6.5 :
 * données fraîches 30 s, un seul réessai (une erreur 4xx ne se répare pas en
 * réessayant), pas de refetch au focus sur les listes métier.
 */
export function Providers({ children }: { children: ReactNode }) {
  const [queryClient] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: {
            staleTime: 30_000,
            retry: 1,
            refetchOnWindowFocus: false,
          },
        },
      }),
  );

  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>{children}</AuthProvider>
    </QueryClientProvider>
  );
}
