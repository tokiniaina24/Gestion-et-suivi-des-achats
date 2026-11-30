import type { PaginationQuery } from "./types";

/**
 * Clés de requête hiérarchiques : invalider `["requests"]` rafraîchit toutes
 * les vues du domaine (liste, détail, timeline, devis).
 */
export const qk = {
  system: () => ["system"] as const,

  requests: {
    all: ["requests"] as const,
    list: (filters: Record<string, unknown>, pagination: PaginationQuery) =>
      ["requests", "list", filters, pagination] as const,
    detail: (id: string) => ["requests", "detail", id] as const,
    timeline: (id: string) => ["requests", "timeline", id] as const,
    quotes: (id: string) => ["requests", "quotes", id] as const,
  },

  approvals: {
    pending: ["approvals", "pending"] as const,
  },

  orders: {
    all: ["orders"] as const,
    list: (filters: Record<string, unknown>, pagination: PaginationQuery) =>
      ["orders", "list", filters, pagination] as const,
    detail: (id: string) => ["orders", "detail", id] as const,
  },

  receptions: {
    byOrder: (orderId: string) => ["receptions", "order", orderId] as const,
  },

  assignments: {
    all: ["assignments"] as const,
    list: (filters: Record<string, unknown>, pagination: PaginationQuery) =>
      ["assignments", "list", filters, pagination] as const,
    detail: (id: string) => ["assignments", "detail", id] as const,
  },

  suppliers: {
    all: ["suppliers"] as const,
    list: (filters: Record<string, unknown>, pagination: PaginationQuery) =>
      ["suppliers", "list", filters, pagination] as const,
    detail: (id: string) => ["suppliers", "detail", id] as const,
  },

  catalog: {
    categories: (includeInactive?: boolean) => ["catalog", "categories", includeInactive] as const,
    items: (filters: Record<string, unknown>, pagination: PaginationQuery) =>
      ["catalog", "items", filters, pagination] as const,
  },

  organization: {
    all: ["organization"] as const,
  },

  users: {
    all: ["users"] as const,
    list: (filters: Record<string, unknown>, pagination: PaginationQuery) =>
      ["users", "list", filters, pagination] as const,
  },

  dashboard: {
    summary: (filters: Record<string, unknown>) => ["dashboard", "summary", filters] as const,
    byCategory: (filters: Record<string, unknown>) => ["dashboard", "by-category", filters] as const,
  },

  notifications: {
    unread: ["notifications", "unread"] as const,
  },

  settings: {
    all: ["settings"] as const,
  },
} as const;
