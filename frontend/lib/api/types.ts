/**
 * Types partagés côté client, alignés sur le contrat d'API
 * (docs/specs/05-api-rest.md). Un type par DTO exposé.
 */

export type PageResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

/** Corps `application/problem+json` renvoyé par le backend. */
export type ApiProblem = {
  type?: string;
  title: string;
  status: number;
  detail?: string;
  code?: string;
  traceId?: string;
  fieldErrors?: Record<string, string>;
};

export type Money = number;

/** Référence minimale d'une agence ou d'un service. */
export type OrganizationRef = {
  id: string;
  code: string;
  name: string;
};

/** Identité et périmètre de l'utilisateur connecté (`/auth/me`, en-tête de session). */
export type UserSummary = {
  id: string;
  employeeNumber: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  active: boolean;
  mustChangePassword: boolean;
  lastLoginAt: string | null;
  roles: string[];
  agency: OrganizationRef | null;
  service: OrganizationRef | null;
};

export type PaginationQuery = {
  page?: number;
  size?: number;
  sort?: string;
};

export type SystemInfo = {
  application: string;
  version: string;
  time: string;
  database: {
    reachable: boolean;
    roles: number | null;
    items: number | null;
    users: number | null;
    schemaVersion: string | null;
  };
};

export type RequestStatus =
  | "BROUILLON"
  | "SOUMISE"
  | "EN_ATTENTE_VALIDATION"
  | "VALIDEE"
  | "REJETEE"
  | "CONSULTATION_FOURNISSEURS"
  | "DEVIS_RECUS"
  | "FOURNISSEUR_RETENU"
  | "COMMANDE_PASSEE"
  | "RECEPTIONNEE"
  | "AFFECTEE"
  | "CLOTUREE"
  | "ANNULEE";

export type RequestPriority = "BASSE" | "NORMALE" | "HAUTE" | "URGENTE";

/** Ligne de liste d'une demande (S3 branchera l'API correspondante). */
export type PurchaseRequestSummary = {
  id: string;
  requestNumber: string | null;
  subject: string;
  status: RequestStatus;
  priority: RequestPriority;
  estimatedBudget: Money;
  requestDate: string;
  requester: { id: string; firstName: string; lastName: string };
  agency: { id: string; code: string; name: string } | null;
  service: { id: string; code: string; name: string } | null;
  category: { id: string; code: string; label: string } | null;
};
