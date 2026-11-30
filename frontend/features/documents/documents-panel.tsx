"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Delete02Icon, Download04Icon, FileUploadIcon } from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import { useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Select } from "@/components/ui/select";
import { useAuth } from "@/features/auth/auth-context";
import {
  deleteDocument,
  docTypeLabels,
  downloadDocument,
  listDocuments,
  uploadDocument,
  type Document,
} from "@/lib/api/resources";
import { formatDateTime } from "@/lib/format";

function humanSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} o`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(0)} Ko`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} Mo`;
}

/** Onglet « Documents » d'une entité : dépôt, liste, téléchargement, suppression. */
export function DocumentsPanel({
  entityType,
  entityId,
  docType = "AUTRE",
}: {
  entityType: "DEMANDE" | "DEVIS" | "COMMANDE" | "RECEPTION" | "AFFECTATION";
  entityId: string;
  docType?: string;
}) {
  const queryClient = useQueryClient();
  const { hasRole } = useAuth();
  const inputRef = useRef<HTMLInputElement>(null);
  const [selectedType, setSelectedType] = useState(docType);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const documentsQuery = useQuery({
    queryKey: ["documents", entityType, entityId],
    queryFn: () => listDocuments(entityType, entityId),
  });

  const uploadMutation = useMutation({
    mutationFn: (file: File) => uploadDocument(entityType, entityId, selectedType, file),
    onSuccess: (document) => {
      setNotice(`${document.originalName} téléversé.`);
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ["documents", entityType, entityId] });
    },
    onError: (err: Error) => {
      setNotice(null);
      setError(err.message);
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => deleteDocument(id),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ["documents", entityType, entityId] });
    },
    onError: (err: Error) => setError(err.message),
  });

  const documents = documentsQuery.data ?? [];

  return (
    <Card>
      <CardHeader>
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div>
            <CardTitle>Documents</CardTitle>
            <CardDescription>
              PDF, images et bureautique jusqu&apos;à 10 Mo. Les droits de l&apos;entité s&apos;appliquent.
            </CardDescription>
          </div>
          <div className="flex items-end gap-1.5">
            <Select
              className="h-8 w-40"
              value={selectedType}
              onChange={(event) => setSelectedType(event.target.value)}
              aria-label="Type de document"
            >
              {Object.entries(docTypeLabels).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </Select>
            <Button size="sm" disabled={uploadMutation.isPending} onClick={() => inputRef.current?.click()}>
              <HugeiconsIcon icon={FileUploadIcon} className="size-3.5" />
              {uploadMutation.isPending ? "Envoi…" : "Ajouter"}
            </Button>
            <input
              ref={inputRef}
              type="file"
              className="hidden"
              accept=".pdf,.jpg,.jpeg,.png,.webp,.docx,.xlsx,.csv"
              onChange={(event) => {
                const file = event.target.files?.[0];
                if (file) uploadMutation.mutate(file);
                event.target.value = "";
              }}
            />
          </div>
        </div>
      </CardHeader>

      <CardContent className="flex flex-col gap-2">
        {notice ? (
          <p className="rounded-md border border-emerald-500/30 bg-emerald-500/10 px-3 py-2 text-xs text-emerald-700 dark:text-emerald-400">
            {notice}
          </p>
        ) : null}
        {error ? (
          <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-xs text-destructive">
            {error}
          </p>
        ) : null}

        {documents.length === 0 ? (
          <p className="rounded-md border border-dashed border-border px-3 py-4 text-center text-xs text-muted-foreground">
            Aucune pièce jointe. Un devis, une facture ou un bon de livraison peut être déposé ici.
          </p>
        ) : (
          documents.map((document) => (
            <DocumentRow
              key={document.id}
              document={document}
              canDelete={hasRole("ADMINISTRATEUR", "GESTIONNAIRE")}
              onDownload={() => void downloadDocument(document)}
              onDelete={() => deleteMutation.mutate(document.id)}
            />
          ))
        )}
      </CardContent>
    </Card>
  );
}

function DocumentRow({
  document,
  canDelete,
  onDownload,
  onDelete,
}: {
  document: Document;
  canDelete: boolean;
  onDownload: () => void;
  onDelete: () => void;
}) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-border px-3 py-2 text-xs">
      <div className="min-w-0">
        <p className="truncate font-medium">{document.originalName}</p>
        <p className="text-[0.6875rem] text-muted-foreground">
          {docTypeLabels[document.docType] ?? document.docType} · {humanSize(document.sizeBytes)} ·{" "}
          {document.uploadedBy ?? "—"} · {formatDateTime(document.createdAt)}
        </p>
      </div>
      <div className="flex items-center gap-1">
        <Button variant="ghost" size="sm" onClick={onDownload}>
          <HugeiconsIcon icon={Download04Icon} className="size-3.5" />
          Télécharger
        </Button>
        {canDelete ? (
          <Button variant="ghost" size="sm" onClick={onDelete} aria-label="Supprimer le document">
            <HugeiconsIcon icon={Delete02Icon} className="size-3.5" />
          </Button>
        ) : null}
      </div>
    </div>
  );
}
