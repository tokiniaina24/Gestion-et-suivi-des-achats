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
import { qk } from "@/lib/api/query-keys";
import {
  createItem,
  deactivateItem,
  listCategories,
  listItems,
  updateItem,
  type Item,
} from "@/lib/api/resources";

const UNITS = ["UNITE", "LOT", "CARTON", "METRE", "KG", "LITRE"];

type EditorState = { mode: "create" } | { mode: "edit"; item: Item } | null;

function ItemEditor({
  state,
  categories,
  onClose,
  onSaved,
}: {
  state: EditorState;
  categories: { id: string; label: string }[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const editing = state?.mode === "edit" ? state.item : undefined;
  const [code, setCode] = useState(editing?.code ?? "");
  const [label, setLabel] = useState(editing?.label ?? "");
  const [unit, setUnit] = useState(editing?.unit ?? "UNITE");
  const [categoryId, setCategoryId] = useState(editing?.category.id ?? categories[0]?.id ?? "");
  const [active, setActive] = useState(editing?.active ?? true);
  const [error, setError] = useState<string | null>(null);

  const mutation = useMutation({
    mutationFn: () =>
      editing
        ? updateItem(editing.id, { code, label, unit, categoryId, active })
        : createItem({ code, label, unit, categoryId, active }),
    onSuccess: () => {
      onSaved();
      onClose();
    },
    onError: (err: Error) => setError(err.message),
  });

  return (
    <form
      className="flex flex-col gap-3"
      onSubmit={(event) => {
        event.preventDefault();
        mutation.mutate();
      }}
    >
      <div className="flex flex-col gap-1">
        <label htmlFor="item-code" className="text-xs font-medium">
          Code
        </label>
        <Input id="item-code" value={code} onChange={(e) => setCode(e.target.value)} placeholder="INFO-LAP" required />
      </div>
      <div className="flex flex-col gap-1">
        <label htmlFor="item-label" className="text-xs font-medium">
          Libellé
        </label>
        <Input id="item-label" value={label} onChange={(e) => setLabel(e.target.value)} placeholder="Ordinateur portable" required />
      </div>
      <div className="grid grid-cols-2 gap-2">
        <div className="flex flex-col gap-1">
          <label htmlFor="item-category" className="text-xs font-medium">
            Catégorie
          </label>
          <Select id="item-category" value={categoryId} onChange={(e) => setCategoryId(e.target.value)} required>
            {categories.map((category) => (
              <option key={category.id} value={category.id}>
                {category.label}
              </option>
            ))}
          </Select>
        </div>
        <div className="flex flex-col gap-1">
          <label htmlFor="item-unit" className="text-xs font-medium">
            Unité
          </label>
          <Select id="item-unit" value={unit} onChange={(e) => setUnit(e.target.value)}>
            {UNITS.map((u) => (
              <option key={u} value={u}>
                {u}
              </option>
            ))}
          </Select>
        </div>
      </div>

      <label className="flex items-center gap-2 text-xs">
        <input
          type="checkbox"
          checked={active}
          onChange={(e) => setActive(e.target.checked)}
          className="size-3.5 accent-primary"
        />
        Article actif (proposé à la saisie)
      </label>

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
          {error}
        </p>
      ) : null}

      <Button type="submit" disabled={mutation.isPending}>
        {mutation.isPending ? "Enregistrement…" : editing ? "Enregistrer" : "Créer l'article"}
      </Button>
    </form>
  );
}

export default function ArticlesPage() {
  const queryClient = useQueryClient();
  const [q, setQ] = useState("");
  const [categoryId, setCategoryId] = useState("");
  const [active, setActive] = useState("");
  const [page, setPage] = useState(0);
  const [editor, setEditor] = useState<EditorState>(null);

  const categoriesQuery = useQuery({
    queryKey: qk.catalog.categories(true),
    queryFn: () => listCategories(true),
    staleTime: 5 * 60_000,
  });

  const itemsQuery = useQuery({
    queryKey: qk.catalog.items({ q, categoryId, active }, { page, size: 20 }),
    queryFn: () => listItems({ q, categoryId, active, page, size: 20 }),
  });

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ["catalog", "items"] });
  };

  const deactivate = useMutation({
    mutationFn: (id: string) => deactivateItem(id),
    onSuccess: refresh,
  });

  const columns = useMemo<ColumnDef<Item, unknown>[]>(
    () => [
      {
        accessorKey: "code",
        header: "Code",
        cell: ({ row }) => <span className="font-mono text-xs">{row.original.code}</span>,
      },
      { accessorKey: "label", header: "Libellé" },
      {
        accessorKey: "category",
        header: "Catégorie",
        cell: ({ row }) => row.original.category.label,
      },
      { accessorKey: "unit", header: "Unité", cell: ({ row }) => <span className="text-xs">{row.original.unit}</span> },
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
            <Button variant="ghost" size="sm" onClick={() => setEditor({ mode: "edit", item: row.original })}>
              Modifier
            </Button>
            <Button variant="ghost" size="sm" onClick={() => deactivate.mutate(row.original.id)}>
              Désactiver
            </Button>
          </div>
        ),
      },
    ],
    [deactivate],
  );

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Articles"
        description="Catalogue des biens achetables, organisé par catégorie. Un article désactivé n'est plus proposé à la saisie."
        actions={
          <Button onClick={() => setEditor({ mode: "create" })}>
            <HugeiconsIcon icon={Add01Icon} className="size-3.5" />
            Nouvel article
          </Button>
        }
      />

      <div className="flex flex-wrap items-end gap-2">
        <div className="w-full max-w-xs">
          <Input
            placeholder="Rechercher un code ou un libellé"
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

      {itemsQuery.isError ? (
        <ErrorState error={itemsQuery.error} onRetry={() => void itemsQuery.refetch()} />
      ) : (
        <DataTable
          columns={columns}
          data={itemsQuery.data?.content ?? []}
          totalElements={itemsQuery.data?.totalElements ?? 0}
          page={page}
          size={20}
          onPageChange={setPage}
          isLoading={itemsQuery.isPending}
          emptyTitle="Aucun article"
          emptyDescription="Créez un article ou ajustez les filtres."
        />
      )}

      <SidePanel
        open={editor !== null}
        onClose={() => setEditor(null)}
        title={editor?.mode === "edit" ? "Modifier l'article" : "Nouvel article"}
        description="Le code est unique et sert de référence dans les demandes."
      >
        {editor ? (
          <ItemEditor
            key={editor.mode === "edit" ? editor.item.id : "create"}
            state={editor}
            categories={categoriesQuery.data ?? []}
            onClose={() => setEditor(null)}
            onSaved={refresh}
          />
        ) : null}
      </SidePanel>
    </div>
  );
}
