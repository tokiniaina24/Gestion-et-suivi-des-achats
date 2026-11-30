import type { RequestPriority, RequestStatus } from "@/lib/api/types";

type BadgeVariant = "default" | "secondary" | "outline" | "success" | "warning" | "destructive" | "info";

export type OrderStatus = "PREPAREE" | "ENVOYEE" | "CONFIRMEE" | "LIVREE_PARTIELLEMENT" | "LIVREE" | "CLOTUREE" | "ANNULEE";

/** Libellés et tons des statuts de commande. */
export const orderStatuses: Record<OrderStatus, { label: string; variant: BadgeVariant }> = {
  PREPAREE: { label: "Préparée", variant: "secondary" },
  ENVOYEE: { label: "Envoyée", variant: "info" },
  CONFIRMEE: { label: "Confirmée", variant: "info" },
  LIVREE_PARTIELLEMENT: { label: "Livrée partiellement", variant: "warning" },
  LIVREE: { label: "Livrée", variant: "success" },
  CLOTUREE: { label: "Clôturée", variant: "success" },
  ANNULEE: { label: "Annulée", variant: "destructive" },
};

export function orderStatusOf(status: string) {
  return orderStatuses[status as OrderStatus] ?? { label: status, variant: "secondary" as BadgeVariant };
}

/** Statuts d'affectation d'un bien du parc. */
export const assignmentStatuses: Record<string, { label: string; variant: BadgeVariant }> = {
  ACTIVE: { label: "Affecté", variant: "success" },
  REVOQUEE: { label: "Révoqué", variant: "secondary" },
  RETOURNEE: { label: "Retourné", variant: "outline" },
};

export const assetConditions: Record<string, { label: string; variant: BadgeVariant }> = {
  NEUF: { label: "Neuf", variant: "success" },
  BON: { label: "Bon état", variant: "info" },
  ENDOMMAGE: { label: "Endommagé", variant: "warning" },
  DEFECTUEUX: { label: "Défectueux", variant: "destructive" },
};

export function assignmentStatusOf(status: string) {
  return assignmentStatuses[status] ?? { label: status, variant: "secondary" as BadgeVariant };
}

export function conditionOf(condition: string) {
  return assetConditions[condition] ?? { label: condition, variant: "secondary" as BadgeVariant };
}

/** Libellés et tons des statuts de demande (source unique de vérité visuelle). */
export const requestStatuses: Record<RequestStatus, { label: string; variant: BadgeVariant }> = {
  BROUILLON: { label: "Brouillon", variant: "secondary" },
  SOUMISE: { label: "Soumise", variant: "info" },
  EN_ATTENTE_VALIDATION: { label: "En attente de validation", variant: "info" },
  VALIDEE: { label: "Validée", variant: "success" },
  REJETEE: { label: "Rejetée", variant: "destructive" },
  CONSULTATION_FOURNISSEURS: { label: "Consultation fournisseurs", variant: "info" },
  DEVIS_RECUS: { label: "Devis reçus", variant: "info" },
  FOURNISSEUR_RETENU: { label: "Fournisseur retenu", variant: "info" },
  COMMANDE_PASSEE: { label: "Commande passée", variant: "info" },
  RECEPTIONNEE: { label: "Réceptionnée", variant: "success" },
  AFFECTEE: { label: "Affectée", variant: "success" },
  CLOTUREE: { label: "Clôturée", variant: "success" },
  ANNULEE: { label: "Annulée", variant: "destructive" },
};

export const priorities: Record<RequestPriority, { label: string; variant: BadgeVariant }> = {
  BASSE: { label: "Basse", variant: "secondary" },
  NORMALE: { label: "Normale", variant: "outline" },
  HAUTE: { label: "Haute", variant: "warning" },
  URGENTE: { label: "Urgente", variant: "destructive" },
};

export function statusOf(status: RequestStatus) {
  return requestStatuses[status] ?? { label: status, variant: "secondary" as BadgeVariant };
}
