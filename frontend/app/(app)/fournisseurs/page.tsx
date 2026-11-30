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
import { Textarea } from "@/components/ui/textarea";
import { qk } from "@/lib/api/query-keys";
import {
  createSupplier,
  deactivateSupplier,
  listCategories,
  listSuppliers,
  updateSupplier,
  type Supplier,
} from "@/lib/api/resources";

type Editor = { mode: "create" } | { mode: "edit"; supplier: Supplier } | null;

export default function SuppliersPage() {
  const queryClient = useQueryClient();
  const [q, setQ] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [active, setActive] = useState("");
  const [page, setPage] = useState(0);
  const [editor, setEditor] = useState<Editor>(null);
  const [error, setError] = useState<string | null>(null);

  const categoriesQuery = useQuery({
    queryKey: qk.catalog.categories(true),
    queryFn: () => listCategories(true),
    staleTime: 5 * 60_000,
  });

  const suppliersQuery = useQuery({
    queryKey: qk.suppliers.list({ q, categoryId, active }, { page, size: 20 }),
    queryFn: () => listSuppliers({ q, categoryId, active, page, size: 20 }),
  });

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: qk.suppliers.all });
  };

  const remove = useMutation({
    mutationFn: (id: string) => deactivateSupplier(id),
    onSuccess: refresh,
    onError: (err: Error) => setError(err.message),
  });

  const columns = useMemo<ColumnDef<Supplier, unknown>[]>(
    () => [
      {
        accessorKey: "companyName",
        header: "Raison sociale",
        cell: ({ row }) => (
          <div className="flex flex-col">
            <span className="font-medium">{row.original.companyName}</span>
            <span className="text-[0.6875rem] text-muted-foreground">{row.original.identificationNo ?? ""}</span>
          </div>
        ),
      },
      {
        accessorKey: "contactName",
        header: "Contact",
        cell: ({ row }) => (
          <div className="text-xs">
            <div>{row.original.contactName ?? "—"}</div>
            <div className="text-muted-foreground">{row.original.phone ?? ""}</div>
          </div>
        ),
      },
      {
        accessorKey: "email",
        header: "Email",
        cell: ({ row }) => <span className="text-xs">{row.original.email ?? "—"}</span>,
      },
      {
        accessorKey: "categories",
        header: "Catégories",
        cell: ({ row }) => (
          <div className="flex flex-wrap gap-1">
            {row.original.categories.map((category) => (
              <Badge key={category.id} variant="secondary">
                {category.label}
              </Badge>
            ))}
          </div>
        ),
      },
      {
        accessorKey: "active",
        header: "Statut",
        cell: ({ row }) =>
          row.original.active ? <Badge variant="success">Actif</Badge> : <Badge variant="secondary">Inactif</Badge>,
      },
      {
        id: "actions",
        header: "",
        cell: ({ row }) => (
          <div className="flex justify-end gap-1">
            <Button variant="ghost" size="sm" onClick={() => setEditor({ mode: "edit", supplier: row.original })}>
              Modifier
            </Button>
            <Button variant="ghost" size="sm" onClick={() => remove.mutate(row.original.id)}>
              Désactiver
            </Button>
          </div>
        ),
      },
    ],
    [remove],
  );

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Fournisseurs"
        description="Raison sociale, contacts et catégories proposées. Les devis et commandes s'appuieront sur ce référentiel."
        actions={
          <Button onClick={() => setEditor({ mode: "create" })}>
            <HugeiconsIcon icon={Add01Icon} className="size-3.5" />
            Nouveau fournisseur
          </Button>
        }
      />

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-xs text-destructive">
          {error}
        </p>
      ) : null}

      <div className="flex flex-wrap items-end gap-2">
        <div className="w-full max-w-xs">
          <Input
            placeholder="Raison sociale, contact ou email"
            value={q}
            onChange={(event) => {
              setQ(event.target.value);
              setPage(0);
            }}
          />
        </div>
        <div className="w-56">
          <Select
            value={categoryId}
            onChange={(event) => {
              setCategoryId(event.target.value);
              setPage(0);
            }}
            aria-label="Filtrer par catégorie"
          >
            <option value="">Toutes les catégories</option>
            {(categoriesQuery.data ?? []).map((category) => (
              <option key={category.id} value={category.id}>
                {category.label}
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

      {suppliersQuery.isError ? (
        <ErrorState error={suppliersQuery.error} onRetry={() => void suppliersQuery.refetch()} />
      ) : (
        <DataTable
          columns={columns}
          data={suppliersQuery.data?.content ?? []}
          totalElements={suppliersQuery.data?.totalElements ?? 0}
          page={page}
          size={20}
          onPageChange={setPage}
          isLoading={suppliersQuery.isPending}
          emptyTitle="Aucun fournisseur"
          emptyDescription="Ajoutez un fournisseur ou ajustez les filtres."
        />
      )}

      <SidePanel
        open={editor !== null}
        onClose={() => setEditor(null)}
        title={editor?.mode === "edit" ? "Modifier le fournisseur" : "Nouveau fournisseur"}
        description="Les catégories servent à filtrer et à proposer les bons fournisseurs lors de la consultation."
      >
        {editor ? (
          <SupplierForm
            key={editor.mode === "edit" ? editor.supplier.id : "create"}
            supplier={editor.mode === "edit" ? editor.supplier : undefined}
            categories={categoriesQuery.data ?? []}
            onDone={() => {
              setEditor(null);
              refresh();
            }}
          />
        ) : null}
      </SidePanel>
    </div>
  );
}

function SupplierForm({
  supplier,
  categories,
  onDone,
}: {
  supplier?: Supplier;
  categories: { id: string; label: string }[];
  onDone: () => void;
}) {
  const [companyName, setCompanyName] = useState(supplier?.companyName ?? "");
  const [address, setAddress] = useState(supplier?.address ?? "");
  const [phone, setPhone] = useState(supplier?.phone ?? "");
  const [email, setEmail] = useState(supplier?.email ?? "");
  const [contactName, setContactName] = useState(supplier?.contactName ?? "");
  const [identificationNo, setIdentificationNo] = useState(supplier?.identificationNo ?? "");
  const [notes, setNotes] = useState(supplier?.notes ?? "");
  const [categoryIds, setCategoryIds] = useState<string[]>(supplier?.categories.map((c) => c.id) ?? []);
  const [active, setActive] = useState(supplier?.active ?? true);
  const [error, setError] = useState<string | null>(null);

  const save = useMutation({
    mutationFn: () => {
      const payload = {
        companyName,
        address,
        phone,
        email,
        contactName,
        identificationNo,
        notes,
        categoryIds,
        active,
      };
      return supplier ? updateSupplier(supplier.id, payload) : createSupplier(payload);
    },
    onSuccess: onDone,
    onError: (err: Error) => setError(err.message),
  });

  const toggle = (id: string) => {
    setCategoryIds((current) => (current.includes(id) ? current.filter((c) => c !== id) : [...current, id]));
  };

  return (
    <form
      className="flex flex-col gap-3"
      onSubmit={(event) => {
        event.preventDefault();
        save.mutate();
      }}
    >
      <div className="flex flex-col gap-1">
        <label htmlFor="supplier-name" className="text-xs font-medium">
          Raison sociale
        </label>
        <Input id="supplier-name" value={companyName} onChange={(e) => setCompanyName(e.target.value)} required />
      </div>

      <div className="grid grid-cols-2 gap-2">
        <div className="flex flex-col gap-1">
          <label htmlFor="supplier-ident" className="text-xs font-medium">
            NIF / STAT
          </label>
          <Input id="supplier-ident" value={identificationNo} onChange={(e) => setIdentificationNo(e.target.value)} />
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor="supplier-phone" className="text-xs font-medium">
            Téléphone
          </label>
          <Input id="supplier-phone" value={phone} onChange={(e) => setPhone(e.target.value)} />
        </div>
      </div>

      <div className="flex flex-col gap-1">
        <label htmlFor="supplier-email" className="text-xs font-medium">
          Email
        </label>
        <Input id="supplier-email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
      </div>

      <div className="flex flex-col gap-1">
        <label htmlFor="supplier-contact" className="text-xs font-medium">
          Personne de contact
        </label>
        <Input id="supplier-contact" value={contactName} onChange={(e) => setContactName(e.target.value)} />
      </div>

      <div className="flex flex-col gap-1">
        <label htmlFor="supplier-address" className="text-xs font-medium">
          Adresse
        </label>
        <Input id="supplier-address" value={address} onChange={(e) => setAddress(e.target.value)} />
      </div>

      <fieldset className="flex flex-col gap-1.5">
        <legend className="mb-1 text-xs font-medium">Catégories proposées</legend>
        {categories.map((category) => (
          <label key={category.id} className="flex items-center gap-2 text-xs">
            <input
              type="checkbox"
              checked={categoryIds.includes(category.id)}
              onChange={() => toggle(category.id)}
              className="size-3.5 accent-primary"
            />
            {category.label}
          </label>
        ))}
      </fieldset>

      <div className="flex flex-col gap-1">
        <label htmlFor="supplier-notes" className="text-xs font-medium">
          Notes
        </label>
        <Textarea id="supplier-notes" value={notes} onChange={(e) => setNotes(e.target.value)} rows={3} />
      </div>

      <label className="flex items-center gap-2 text-xs">
        <input
          type="checkbox"
          checked={active}
          onChange={(e) => setActive(e.target.checked)}
          className="size-3.5 accent-primary"
        />
        Fournisseur actif
      </label>

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
          {error}
        </p>
      ) : null}

      <Button type="submit" disabled={save.isPending}>
        {save.isPending ? "Enregistrement…" : supplier ? "Enregistrer" : "Créer le fournisseur"}
      </Button>
    </form>
  );
}
