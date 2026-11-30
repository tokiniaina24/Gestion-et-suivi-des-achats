"use client";

import { Logout01Icon, Search01Icon, UserCircleIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { NotificationBell } from "@/components/layout/notification-bell";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuth } from "@/features/auth/auth-context";

const roleLabels: Record<string, string> = {
  ADMINISTRATEUR: "Administrateur",
  DEMANDEUR: "Demandeur",
  RESPONSABLE: "Responsable",
  GESTIONNAIRE: "Gestionnaire",
  AUDITEUR: "Auditeur",
};

export function Topbar() {
  const { user, status, logout } = useAuth();
  const router = useRouter();
  const [query, setQuery] = useState("");

  return (
    <header className="sticky top-0 z-10 flex h-14 items-center gap-3 border-b border-border bg-background/85 px-4 backdrop-blur md:px-8">
      <form
        className="relative w-full max-w-sm"
        onSubmit={(event) => {
          event.preventDefault();
          const term = query.trim();
          if (term.length >= 2) {
            router.push(`/recherche?q=${encodeURIComponent(term)}`);
          }
        }}
      >
        <HugeiconsIcon
          icon={Search01Icon}
          className="pointer-events-none absolute top-1/2 left-2 size-3.5 -translate-y-1/2 text-muted-foreground"
        />
        <Input
          type="search"
          placeholder="Rechercher un numéro, un fournisseur, un bien…"
          className="pl-7"
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          aria-label="Recherche globale"
        />
      </form>

      <div className="ml-auto flex items-center gap-2 text-xs whitespace-nowrap">
        {status === "loading" ? (
          <Skeleton className="h-5 w-40" />
        ) : user ? (
          <>
            <NotificationBell />
            <HugeiconsIcon icon={UserCircleIcon} className="size-4 text-muted-foreground" />
            <span className="font-medium">
              {user.firstName} {user.lastName}
            </span>
            {user.roles.slice(0, 1).map((role) => (
              <Badge key={role} variant="secondary">
                {roleLabels[role] ?? role}
              </Badge>
            ))}
            {user.agency ? (
              <span className="hidden text-muted-foreground lg:inline">· {user.agency.name}</span>
            ) : null}
            <Button
              variant="ghost"
              size="icon-sm"
              onClick={() => void logout()}
              aria-label="Se déconnecter"
              title="Se déconnecter"
            >
              <HugeiconsIcon icon={Logout01Icon} className="size-3.5" />
            </Button>
          </>
        ) : (
          <span className="text-muted-foreground">Non connecté</span>
        )}
      </div>
    </header>
  );
}
