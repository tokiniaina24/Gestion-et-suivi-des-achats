"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import type { ColumnDef } from "@tanstack/react-table";
import { Add01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { useMemo, useState } from "react";
import { DataTable } from "@/components/data-table/data-table";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Select } from "@/components/ui/select";
import { SidePanel } from "@/components/ui/side-panel";
import { ROLES, TemporaryPasswordNotice, UserForm } from "@/features/users/user-form";
import { qk } from "@/lib/api/query-keys";
import {
  listAgencies,
  listServices,
  listUsers,
  resetUserPassword,
  setUserStatus,
} from "@/lib/api/resources";
import type { UserSummary } from "@/lib/api/types";
import { formatDateTime } from "@/lib/format";

export default function UsersPage() {
  const queryClient = useQueryClient();
  const [q, setQ] = useState("");
  const [role, setRole] = useState("");
  const [active, setActive] = useState("");
  const [page, setPage] = useState(0);

  const [panel, setPanel] = useState<{ mode: "create" } | { mode: "edit"; user: UserSummary } | null>(null);
  const [notice, setNotice] = useState<{ message: string; password?: string } | null>(null);

  const filters = useMemo(() => ({ q, role, active }), [q, role, active]);

  const usersQuery = useQuery({
    queryKey: qk.users.list(filters, { page, size: 20 }),
    queryFn: () => listUsers({ q, role, active, page, size: 20 }),
  });

  const organizationQuery = useQuery({
    queryKey: qk.organization.all,
    queryFn: async () => ({ agencies: await listAgencies(), services: await listServices() }),
    staleTime: 5 * 60_000,
  });

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: qk.users.all });
  };

  const statusMutation = useMutation({
    mutationFn: ({ id, active: next }: { id: string; active: boolean }) => setUserStatus(id, next),
    onSuccess: (user) => {
      setNotice({ message: user.active ? "Compte réactivé." : "Compte désactivé, sessions révoquées." });
      invalidate();
    },
  });

  const resetMutation = useMutation({
    mutationFn: (id: string) => resetUserPassword(id),
    onSuccess: (result) => {
      setNotice({ message: "Mot de passe réinitialisé.", password: result.temporaryPassword });
      invalidate();
    },
  });

  const columns = useMemo<ColumnDef<UserSummary, unknown>[]>(
    () => [
      {
        accessorKey: "employeeNumber",
        header: "Matricule",
        cell: ({ row }) => <span className="font-mono text-xs">{row.original.employeeNumber}</span>,
      },
      {
        accessorKey: "lastName",
        header: "Nom",
        cell: ({ row }) => (
          <div className="flex flex-col">
            <span className="font-medium">
              {row.original.firstName} {row.original.lastName}
            </span>
            <span className="text-[0.6875rem] text-muted-foreground">{row.original.email}</span>
          </div>
        ),
      },
      {
        accessorKey: "roles",
        header: "Rôles",
        cell: ({ row }) => (
          <div className="flex flex-wrap gap-1">
            {row.original.roles.map((code) => (
              <Badge key={code} variant="secondary">
                {ROLES.find((role) => role.code === code)?.label ?? code}
              </Badge>
            ))}
          </div>
        ),
      },
      {
        accessorKey: "agency",
        header: "Agence / service",
        cell: ({ row }) => (
          <div className="text-xs">
            <div>{row.original.agency?.name ?? "—"}</div>
            <div className="text-muted-foreground">{row.original.service?.name ?? ""}</div>
          </div>
        ),
      },
      {
        accessorKey: "lastLoginAt",
        header: "Dernière connexion",
        cell: ({ row }) => (
          <span className="text-xs text-muted-foreground">{formatDateTime(row.original.lastLoginAt)}</span>
        ),
      },
      {
        accessorKey: "active",
        header: "Statut",
        cell: ({ row }) =>
          row.original.active ? <Badge variant="success">Actif</Badge> : <Badge variant="destructive">Inactif</Badge>,
      },
      {
        id: "actions",
        header: "",
        cell: ({ row }) => {
          const user = row.original;
          return (
            <div className="flex justify-end gap-1">
              <Button variant="ghost" size="sm" onClick={() => setPanel({ mode: "edit", user })}>
                Modifier
              </Button>
              <Button
                variant="ghost"
                size="sm"
                onClick={() => statusMutation.mutate({ id: user.id, active: !user.active })}
              >
                {user.active ? "Désactiver" : "Activer"}
              </Button>
              <Button variant="ghost" size="sm" onClick={() => resetMutation.mutate(user.id)}>
                Réinit. MDP
              </Button>
            </div>
          );
        },
      },
    ],
    [resetMutation, statusMutation],
  );

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Utilisateurs"
        description="Comptes, rôles, rattachement aux agences et services. La désactivation révoque immédiatement les sessions."
        actions={
          <Button onClick={() => setPanel({ mode: "create" })}>
            <HugeiconsIcon icon={Add01Icon} className="size-3.5" />
            Nouveau compte
          </Button>
        }
      />

      {notice ? (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-border bg-muted/40 px-3 py-2">
          <span className="text-xs">{notice.message}</span>
          {notice.password ? (
            <div className="flex-1">
              <TemporaryPasswordNotice password={notice.password} />
            </div>
          ) : null}
          <Button variant="ghost" size="sm" onClick={() => setNotice(null)}>
            Fermer
          </Button>
        </div>
      ) : null}

      <div className="flex flex-wrap items-end gap-2">
        <div className="w-full max-w-xs">
          <Input
            placeholder="Rechercher un nom, un email, un matricule"
            value={q}
            onChange={(event) => {
              setQ(event.target.value);
              setPage(0);
            }}
          />
        </div>
        <div className="w-44">
          <Select
            value={role}
            onChange={(event) => {
              setRole(event.target.value);
              setPage(0);
            }}
            aria-label="Filtrer par rôle"
          >
            <option value="">Tous les rôles</option>
            {ROLES.map((r) => (
              <option key={r.code} value={r.code}>
                {r.label}
              </option>
            ))}
          </Select>
        </div>
        <div className="w-36">
          <Select
            value={active}
            onChange={(event) => {
              setActive(event.target.value);
              setPage(0);
            }}
            aria-label="Filtrer par statut"
          >
            <option value="">Tous</option>
            <option value="true">Actifs</option>
            <option value="false">Inactifs</option>
          </Select>
        </div>
      </div>

      {usersQuery.isError ? (
        <ErrorState error={usersQuery.error} onRetry={() => void usersQuery.refetch()} />
      ) : (
        <DataTable
          columns={columns}
          data={usersQuery.data?.content ?? []}
          totalElements={usersQuery.data?.totalElements ?? 0}
          page={page}
          size={20}
          onPageChange={setPage}
          isLoading={usersQuery.isPending}
          emptyTitle="Aucun compte pour ces filtres"
          emptyDescription="Ajustez la recherche ou créez un compte."
        />
      )}

      <SidePanel
        open={panel !== null}
        onClose={() => setPanel(null)}
        title={panel?.mode === "edit" ? "Modifier le compte" : "Nouveau compte"}
        description={
          panel?.mode === "edit"
            ? "Identité, rattachement et rôles."
            : "Un mot de passe temporaire est généré ; il devra être changé à la première connexion."
        }
      >
        {panel ? (
          <UserForm
            key={panel.mode === "edit" ? panel.user.id : "create"}
            user={panel.mode === "edit" ? panel.user : undefined}
            agencies={organizationQuery.data?.agencies ?? []}
            services={organizationQuery.data?.services ?? []}
            onSaved={(message, password) => {
              setNotice({ message, password });
              setPanel(null);
              invalidate();
            }}
          />
        ) : null}
      </SidePanel>
    </div>
  );
}
