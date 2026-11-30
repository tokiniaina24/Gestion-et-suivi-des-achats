"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Add01Icon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { useState } from "react";
import { ErrorState } from "@/components/feedback/error-state";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { SidePanel } from "@/components/ui/side-panel";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { qk } from "@/lib/api/query-keys";
import { createCategory, deactivateCategory, listCategories, updateCategory, type Category } from "@/lib/api/resources";

type Editor = { mode: "create" } | { mode: "edit"; category: Category } | null;

export default function CategoriesPage() {
  const queryClient = useQueryClient();
  const [editor, setEditor] = useState<Editor>(null);
  const [error, setError] = useState<string | null>(null);

  const categoriesQuery = useQuery({
    queryKey: qk.catalog.categories(true),
    queryFn: () => listCategories(true),
  });

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ["catalog"] });
  };

  const remove = useMutation({
    mutationFn: (id: string) => deactivateCategory(id),
    onSuccess: refresh,
    onError: (err: Error) => setError(err.message),
  });

  return (
    <div className="flex flex-col gap-4">
      <PageHeader
        title="Catégories"
        description="Quatre familles structurent le catalogue (informatique, mobilier, fournitures, autres équipements)."
        actions={
          <Button onClick={() => setEditor({ mode: "create" })}>
            <HugeiconsIcon icon={Add01Icon} className="size-3.5" />
            Nouvelle catégorie
          </Button>
        }
      />

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-xs text-destructive">
          {error}
        </p>
      ) : null}

      {categoriesQuery.isError ? (
        <ErrorState error={categoriesQuery.error} onRetry={() => void categoriesQuery.refetch()} />
      ) : (
        <div className="overflow-hidden rounded-lg border border-border bg-card">
          <Table>
            <TableHeader>
              <TableRow className="hover:bg-transparent">
                <TableHead>Code</TableHead>
                <TableHead>Libellé</TableHead>
                <TableHead>Ordre</TableHead>
                <TableHead>Statut</TableHead>
                <TableHead />
              </TableRow>
            </TableHeader>
            <TableBody>
              {(categoriesQuery.data ?? []).map((category) => (
                <TableRow key={category.id}>
                  <TableCell className="font-mono text-xs">{category.code}</TableCell>
                  <TableCell className="font-medium">{category.label}</TableCell>
                  <TableCell className="text-xs text-muted-foreground">{category.position}</TableCell>
                  <TableCell>
                    {category.active ? (
                      <Badge variant="success">Active</Badge>
                    ) : (
                      <Badge variant="secondary">Inactive</Badge>
                    )}
                  </TableCell>
                  <TableCell>
                    <div className="flex justify-end gap-1">
                      <Button variant="ghost" size="sm" onClick={() => setEditor({ mode: "edit", category })}>
                        Modifier
                      </Button>
                      <Button variant="ghost" size="sm" onClick={() => remove.mutate(category.id)}>
                        Désactiver
                      </Button>
                    </div>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </div>
      )}

      <SidePanel
        open={editor !== null}
        onClose={() => setEditor(null)}
        title={editor?.mode === "edit" ? "Modifier la catégorie" : "Nouvelle catégorie"}
        description="Une catégorie contenant des articles ne peut pas être supprimée."
      >
        {editor ? (
          <CategoryForm
            key={editor.mode === "edit" ? editor.category.id : "create"}
            category={editor.mode === "edit" ? editor.category : undefined}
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

function CategoryForm({ category, onDone }: { category?: Category; onDone: () => void }) {
  const [code, setCode] = useState(category?.code ?? "");
  const [label, setLabel] = useState(category?.label ?? "");
  const [position, setPosition] = useState(String(category?.position ?? 0));
  const [active, setActive] = useState(category?.active ?? true);
  const [error, setError] = useState<string | null>(null);

  const save = useMutation({
    mutationFn: () =>
      category
        ? updateCategory(category.id, { code, label, position: Number(position) || 0, active })
        : createCategory({ code, label, position: Number(position) || 0, active }),
    onSuccess: onDone,
    onError: (err: Error) => setError(err.message),
  });

  return (
    <form
      className="flex flex-col gap-3"
      onSubmit={(event) => {
        event.preventDefault();
        save.mutate();
      }}
    >
      <div className="flex flex-col gap-1">
        <label htmlFor="category-code" className="text-xs font-medium">
          Code
        </label>
        <Input id="category-code" value={code} onChange={(e) => setCode(e.target.value)} placeholder="INFO" required />
      </div>
      <div className="flex flex-col gap-1">
        <label htmlFor="category-label" className="text-xs font-medium">
          Libellé
        </label>
        <Input
          id="category-label"
          value={label}
          onChange={(e) => setLabel(e.target.value)}
          placeholder="Matériel informatique"
          required
        />
      </div>
      <div className="flex flex-col gap-1">
        <label htmlFor="category-position" className="text-xs font-medium">
          Ordre d&apos;affichage
        </label>
        <Input
          id="category-position"
          type="number"
          value={position}
          onChange={(e) => setPosition(e.target.value)}
        />
      </div>
      <label className="flex items-center gap-2 text-xs">
        <input
          type="checkbox"
          checked={active}
          onChange={(e) => setActive(e.target.checked)}
          className="size-3.5 accent-primary"
        />
        Catégorie active
      </label>

      {error ? (
        <p role="alert" className="rounded-md bg-destructive/10 px-2.5 py-2 text-[0.6875rem] text-destructive">
          {error}
        </p>
      ) : null}

      <Button type="submit" disabled={save.isPending}>
        {save.isPending ? "Enregistrement…" : category ? "Enregistrer" : "Créer la catégorie"}
      </Button>
    </form>
  );
}
