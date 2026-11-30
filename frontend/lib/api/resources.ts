import { apiFetch, buildQuery, getAccessToken } from "./client";
import type { PageResponse, UserSummary } from "./types";

export type OrganizationItem = { id: string; code: string; name: string; city?: string | null; active: boolean };

export type Category = { id: string; code: string; label: string; position: number; active: boolean };

export type Item = {
  id: string;
  code: string;
  label: string;
  unit: string;
  active: boolean;
  category: Category;
};

export type Supplier = {
  id: string;
  companyName: string;
  address: string | null;
  phone: string | null;
  email: string | null;
  contactName: string | null;
  identificationNo: string | null;
  notes: string | null;
  active: boolean;
  categories: Category[];
};

export type ServiceItem = { id: string; code: string; name: string; active: boolean; agency: OrganizationItem | null };

/** ---------------------------------------------------------------- utilisateurs */

export function listUsers(params: {
  q?: string;
  role?: string;
  active?: string;
  page?: number;
  size?: number;
}): Promise<PageResponse<UserSummary>> {
  return apiFetch(`/users${buildQuery({ ...params, size: params.size ?? 20, page: params.page ?? 0 })}`);
}

export function updateUserRoles(id: string, roleCodes: string[]): Promise<UserSummary> {
  return apiFetch(`/users/${id}/roles`, { method: "PUT", body: { roleCodes } });
}

export function setUserStatus(id: string, active: boolean): Promise<UserSummary> {
  return apiFetch(`/users/${id}/status`, { method: "PATCH", body: { active } });
}

export function resetUserPassword(id: string): Promise<{ temporaryPassword: string }> {
  return apiFetch(`/users/${id}/password-reset`, { method: "POST" });
}

export type CreateUserPayload = {
  employeeNumber: string;
  firstName: string;
  lastName: string;
  email: string;
  phone?: string;
  agencyId?: string | null;
  serviceId?: string | null;
  roles: string[];
};

export function createUser(payload: CreateUserPayload): Promise<{ user: UserSummary; temporaryPassword: string }> {
  return apiFetch("/users", { method: "POST", body: payload });
}

export function updateUser(
  id: string,
  payload: { firstName: string; lastName: string; email: string; phone?: string; agencyId?: string | null; serviceId?: string | null },
): Promise<UserSummary> {
  return apiFetch(`/users/${id}`, { method: "PUT", body: payload });
}

/** ---------------------------------------------------------------- organisation */

export function listAgencies(includeInactive = true): Promise<OrganizationItem[]> {
  return apiFetch(`/agencies${buildQuery({ includeInactive })}`);
}

export function listServices(includeInactive = true): Promise<ServiceItem[]> {
  return apiFetch(`/services${buildQuery({ includeInactive })}`);
}

export function createAgency(payload: { code: string; name: string; city?: string; active: boolean }) {
  return apiFetch<OrganizationItem>("/agencies", { method: "POST", body: payload });
}

export function createService(payload: { code: string; name: string; agencyId?: string | null; active: boolean }) {
  return apiFetch<ServiceItem>("/services", { method: "POST", body: payload });
}

/** ------------------------------------------------------------------- catalogue */

export function listCategories(includeInactive = true): Promise<Category[]> {
  return apiFetch(`/categories${buildQuery({ includeInactive })}`);
}

export function createCategory(payload: { code: string; label: string; position: number; active: boolean }) {
  return apiFetch<Category>("/categories", { method: "POST", body: payload });
}

export function updateCategory(
  id: string,
  payload: { code: string; label: string; position: number; active: boolean },
) {
  return apiFetch<Category>(`/categories/${id}`, { method: "PUT", body: payload });
}

export function deactivateCategory(id: string): Promise<void> {
  return apiFetch<void>(`/categories/${id}`, { method: "DELETE" });
}

export function listItems(params: {
  q?: string;
  categoryId?: string;
  active?: string;
  page?: number;
  size?: number;
}): Promise<PageResponse<Item>> {
  return apiFetch(`/items${buildQuery({ ...params, size: params.size ?? 20, page: params.page ?? 0 })}`);
}

export function createItem(payload: {
  code: string;
  label: string;
  unit: string;
  categoryId: string;
  active: boolean;
}) {
  return apiFetch<Item>("/items", { method: "POST", body: payload });
}

export function updateItem(
  id: string,
  payload: { code: string; label: string; unit: string; categoryId: string; active: boolean },
) {
  return apiFetch<Item>(`/items/${id}`, { method: "PUT", body: payload });
}

export function deactivateItem(id: string): Promise<void> {
  return apiFetch<void>(`/items/${id}`, { method: "DELETE" });
}

/** ----------------------------------------------------------------- fournisseurs */

export function listSuppliers(params: {
  q?: string;
  categoryId?: string;
  active?: string;
  page?: number;
  size?: number;
}): Promise<PageResponse<Supplier>> {
  return apiFetch(`/suppliers${buildQuery({ ...params, size: params.size ?? 20, page: params.page ?? 0 })}`);
}

export type SupplierPayload = {
  companyName: string;
  address?: string;
  phone?: string;
  email?: string;
  contactName?: string;
  identificationNo?: string;
  notes?: string;
  categoryIds: string[];
  active: boolean;
};

export function createSupplier(payload: SupplierPayload): Promise<Supplier> {
  return apiFetch("/suppliers", { method: "POST", body: payload });
}

export function updateSupplier(id: string, payload: SupplierPayload): Promise<Supplier> {
  return apiFetch(`/suppliers/${id}`, { method: "PUT", body: payload });
}

export function deactivateSupplier(id: string): Promise<void> {
  return apiFetch<void>(`/suppliers/${id}`, { method: "DELETE" });
}

/** ------------------------------------------------------------------ demandes */

export type RequestRef = { id: string; code: string | null; name: string | null };

export type RequestPerson = { id: string; firstName: string; lastName: string };

export type RequestSummary = {
  id: string;
  requestNumber: string | null;
  subject: string;
  status: import("./types").RequestStatus;
  priority: import("./types").RequestPriority;
  estimatedBudget: number;
  requestDate: string;
  requester: RequestPerson;
  agency: RequestRef | null;
  service: RequestRef | null;
  category: RequestRef | null;
};

export type RequestLine = {
  id: string;
  lineNo: number;
  itemId: string | null;
  designation: string;
  quantity: number;
  unit: string;
  characteristics: string | null;
  estimatedPrice: number | null;
  estimatedTotal: number;
};

export type RequestDetail = RequestSummary & {
  justification: string;
  linesTotal: number;
  submittedAt: string | null;
  createdAt: string | null;
  rejectionReason: string | null;
  version: number;
  lines: RequestLine[];
};

export function listRequests(params: {
  q?: string;
  status?: string;
  categoryId?: string;
  from?: string;
  to?: string;
  agencyId?: string;
  page?: number;
  size?: number;
}): Promise<PageResponse<RequestSummary>> {
  return apiFetch(`/purchase-requests${buildQuery({ ...params, page: params.page ?? 0, size: params.size ?? 20 })}`);
}

export function getRequest(id: string): Promise<RequestDetail> {
  return apiFetch(`/purchase-requests/${id}`);
}

export type RequestLinePayload = {
  itemId?: string | null;
  designation: string;
  quantity: number;
  unit: string;
  characteristics?: string;
  estimatedPrice?: number;
};

export type RequestPayload = {
  subject: string;
  justification: string;
  categoryId?: string | null;
  agencyId?: string | null;
  serviceId?: string | null;
  priority: string;
  estimatedBudget: number;
  lines: RequestLinePayload[];
};

export function createRequest(payload: RequestPayload): Promise<RequestDetail> {
  return apiFetch("/purchase-requests", { method: "POST", body: payload });
}

export function updateRequest(id: string, payload: RequestPayload): Promise<RequestDetail> {
  return apiFetch(`/purchase-requests/${id}`, { method: "PUT", body: payload });
}

export function submitRequest(id: string): Promise<RequestDetail> {
  return apiFetch(`/purchase-requests/${id}/submit`, { method: "POST" });
}

export type PendingApproval = {
  approvalId: string;
  level: number;
  requestId: string;
  requestNumber: string;
  subject: string;
  requesterName: string;
  agencyName: string | null;
  serviceName: string | null;
  priority: string;
  estimatedBudget: number;
  submittedAt: string | null;
};

export type ApprovalRecord = {
  id: string;
  level: number;
  decision: "EN_ATTENTE" | "APPROUVE" | "REJETE";
  approverName: string | null;
  comment: string | null;
  decidedAt: string | null;
  createdAt: string | null;
};

export type TimelineEntry = {
  id: number;
  action: string;
  statusBefore: string | null;
  statusAfter: string | null;
  actorName: string;
  createdAt: string;
  payload: string | null;
};

export function listPendingApprovals(): Promise<PendingApproval[]> {
  return apiFetch("/approvals/pending");
}

export function approveRequest(approvalId: string, comment?: string): Promise<RequestDetail> {
  return apiFetch(`/approvals/${approvalId}/approve`, { method: "POST", body: { comment } });
}

export function rejectRequest(approvalId: string, comment: string): Promise<RequestDetail> {
  return apiFetch(`/approvals/${approvalId}/reject`, { method: "POST", body: { comment } });
}

export function listApprovals(requestId: string): Promise<ApprovalRecord[]> {
  return apiFetch(`/purchase-requests/${requestId}/approvals`);
}

export function getTimeline(requestId: string): Promise<TimelineEntry[]> {
  return apiFetch(`/purchase-requests/${requestId}/timeline`);
}

/** --------------------------------------------------------------------- devis */

export type Quote = {
  id: string;
  supplier: { id: string; companyName: string };
  amount: number;
  leadTimeDays: number;
  receivedOn: string;
  validUntil: string | null;
  status: "RECU" | "RETENU" | "ECARTE" | "EXPIRE";
  comment: string | null;
};

export type QuoteComparisonLine = {
  id: string;
  supplier: { id: string; companyName: string };
  amount: number;
  leadTimeDays: number;
  status: string;
  diffToLowest: number;
  diffToShortestLeadTime: number;
  budgetGap: number;
  withinBudget: boolean;
};

export type QuoteComparison = {
  requestId: string;
  estimatedBudget: number;
  lowestAmount: number;
  shortestLeadTime: number | null;
  quotes: QuoteComparisonLine[];
};

export type QuotePayload = {
  supplierId: string;
  amount: number;
  leadTimeDays: number;
  receivedOn?: string;
  validUntil?: string | null;
  comment?: string;
};

export type OrderLine = {
  id: string;
  lineNo: number;
  designation: string;
  quantity: number;
  unit: string;
  unitPrice: number;
  lineAmount: number;
  receivedQuantity: number;
  remainingQuantity: number;
};

export type ReceiptRef = {
  id: string;
  receptionNumber: string;
  date: string;
  status: string;
};

export type Order = {
  id: string;
  orderNumber: string;
  status: string;
  orderDate: string;
  expectedDelivery: string | null;
  totalAmount: number;
  requestId: string;
  requestNumber: string;
  quoteId: string;
  supplier: { id: string; companyName: string };
  lines: OrderLine[];
  receiptProgress: number;
  receptions: ReceiptRef[];
  createdAt: string;
};

export type ReceptionLine = {
  id: string;
  orderLineId: string;
  designation: string;
  quantityReceived: number;
  unit: string;
  condition: string;
  observations: string | null;
};

export type Reception = {
  id: string;
  receptionNumber: string;
  orderId: string;
  orderNumber: string;
  date: string;
  status: string;
  deliveryNoteNo: string | null;
  observations: string | null;
  receivedBy: string;
  lines: ReceptionLine[];
  createdAt: string;
};

export type ReceiptProgressLine = {
  orderLineId: string;
  designation: string;
  ordered: number;
  received: number;
  remaining: number;
  unit: string;
};

export type ReceiptProgress = {
  orderId: string;
  orderNumber: string;
  progress: number;
  complete: boolean;
  lines: ReceiptProgressLine[];
  receptions: Reception[];
};

/** ---------------------------------------------------------------------- parc */

export type AssignmentRef = { id: string; name: string };

export type Assignment = {
  id: string;
  assetName: string;
  inventoryNumber: string;
  condition: string;
  status: string;
  assignedOn: string;
  releasedOn: string | null;
  notes: string | null;
  holder: AssignmentRef | null;
  service: AssignmentRef | null;
  agency: AssignmentRef | null;
  categoryCode: string | null;
  assignedBy: string;
  orderLineId: string | null;
  receptionLineId: string | null;
  orderNumber: string | null;
  requestNumber: string | null;
  receptionNumber: string | null;
  createdAt: string;
};

export type AssignableLine = {
  receptionLineId: string;
  orderNumber: string;
  designation: string;
  received: number;
  assigned: number;
  remaining: number;
  unit: string;
  condition: string;
};

export type AssignmentLifecycle = {
  requestNumber: string;
  requestDate: string;
  requestStatus: string;
  orderNumber: string;
  orderDate: string;
  orderStatus: string;
  receptionNumber: string | null;
  receptionDate: string | null;
  history: Assignment[];
};

export type AssignmentDetail = {
  assignment: Assignment;
  lifecycle: AssignmentLifecycle;
};

export type AssignmentQuery = {
  q?: string;
  agencyId?: string;
  serviceId?: string;
  userId?: string;
  status?: string;
  condition?: string;
  categoryCode?: string;
  page?: number;
  size?: number;
};

export type DirectoryUser = {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  service: string | null;
  agency: string | null;
};

export function listAssignments(params: AssignmentQuery = {}): Promise<PageResponse<Assignment>> {
  return apiFetch(`/assignments${buildQuery({ ...params })}`);
}

export function getAssignment(id: string): Promise<AssignmentDetail> {
  return apiFetch(`/assignments/${id}`);
}

export function listAssignableLines(q?: string): Promise<AssignableLine[]> {
  return apiFetch(`/assignments/assignable-lines${buildQuery({ q })}`);
}

export function createAssignment(payload: {
  receptionLineId: string;
  assetName?: string;
  inventoryNumber?: string;
  userId?: string;
  serviceId?: string;
  condition?: string;
  notes?: string;
}): Promise<Assignment> {
  return apiFetch(`/assignments`, { method: "POST", body: payload });
}

export function revokeAssignment(id: string, reason?: string): Promise<Assignment> {
  return apiFetch(`/assignments/${id}/revoke`, { method: "POST", body: { reason } });
}

export function reassignAssignment(
  id: string,
  payload: { userId?: string; serviceId?: string; condition?: string; notes?: string },
): Promise<Assignment> {
  return apiFetch(`/assignments/${id}/reassign`, { method: "POST", body: payload });
}

export function directoryUsers(q?: string): Promise<DirectoryUser[]> {
  return apiFetch(`/directory/users${buildQuery({ q })}`);
}

/** ----------------------------------------------------------------- documents */

export type Document = {
  id: string;
  entityType: string;
  entityId: string;
  docType: string;
  originalName: string;
  mimeType: string;
  sizeBytes: number;
  uploadedBy: string | null;
  createdAt: string;
};

export const docTypeLabels: Record<string, string> = {
  DEMANDE: "Demande",
  DEVIS: "Devis",
  BON_COMMANDE: "Bon de commande",
  FACTURE: "Facture",
  BON_LIVRAISON: "Bon de livraison",
  PV_RECEPTION: "PV de réception",
  AUTRE: "Autre",
};

export function listDocuments(entityType: string, entityId: string): Promise<Document[]> {
  return apiFetch(`/documents${buildQuery({ entityType, entityId })}`);
}

export async function uploadDocument(
  entityType: string,
  entityId: string,
  docType: string,
  file: File,
): Promise<Document> {
  const form = new FormData();
  form.append("entityType", entityType);
  form.append("entityId", entityId);
  form.append("docType", docType);
  form.append("file", file);

  const headers: Record<string, string> = {};
  const token = getAccessToken();
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(
    `${process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080/api/v1"}/documents`,
    { method: "POST", body: form, headers, credentials: "include" },
  );
  if (!response.ok) {
    let message = "Le document n'a pas pu être téléversé.";
    try {
      const problem = (await response.json()) as { detail?: string; fieldErrors?: Record<string, string> };
      message = problem.detail ?? Object.values(problem.fieldErrors ?? {})[0] ?? message;
    } catch {
      // corps non JSON
    }
    throw new Error(message);
  }
  return (await response.json()) as Document;
}

export async function downloadDocument(doc: Document): Promise<void> {
  const headers: Record<string, string> = {};
  const token = getAccessToken();
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(
    `${process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080/api/v1"}/documents/${doc.id}/content`,
    { headers, credentials: "include" },
  );
  if (!response.ok) throw new Error("Téléchargement impossible.");
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = window.document.createElement("a");
  link.href = url;
  link.download = doc.originalName;
  window.document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export function deleteDocument(id: string): Promise<void> {
  return apiFetch(`/documents/${id}`, { method: "DELETE" });
}

/** ---------------------------------------------------------------- dashboard */

export type DashboardSummary = {
  requests: { total: number; pending: number; validated: number; rejected: number; draft: number };
  orders: { inProgress: number; delivered: number; late: number };
  receptionsPending: number;
  totalPurchases: number;
  byCategory: { code: string; label: string; amount: number }[];
};

export type MonthlyAmount = { month: string; amount: number };
export type SupplierAmount = { supplier: string; amount: number };
export type PendingWork = { validations: number; receptions: number };

export function dashboardSummary(params: { from?: string; to?: string; agencyId?: string } = {}) {
  return apiFetch<DashboardSummary>(`/dashboard/summary${buildQuery({ ...params })}`);
}

export function purchasesByMonth(months = 12, agencyId?: string): Promise<MonthlyAmount[]> {
  return apiFetch(`/dashboard/purchases-by-month${buildQuery({ months, agencyId })}`);
}

export function purchasesBySupplier(limit = 5, agencyId?: string): Promise<SupplierAmount[]> {
  return apiFetch(`/dashboard/purchases-by-supplier${buildQuery({ limit, agencyId })}`);
}

export function dashboardPending(): Promise<PendingWork> {
  return apiFetch(`/dashboard/pending`);
}

/** -------------------------------------------------------- recherche & notifications */

export type SearchHit = {
  kind: "DEMANDE" | "COMMANDE" | "FOURNISSEUR" | "BIEN";
  id: string;
  reference: string;
  label: string;
  detail: string;
};

export type Notification = {
  id: string;
  type: string;
  title: string;
  message: string | null;
  link: string | null;
  readAt: string | null;
  createdAt: string;
};

export function globalSearch(q: string): Promise<SearchHit[]> {
  return apiFetch(`/search${buildQuery({ q })}`);
}

export function searchRequests(params: Record<string, unknown>): Promise<PageResponse<RequestSummary>> {
  return apiFetch(`/purchase-requests${buildQuery({ ...params })}`);
}

export function listNotifications(unread = false, size = 10): Promise<PageResponse<Notification>> {
  return apiFetch(`/notifications${buildQuery({ unread, size })}`);
}

export function unreadNotificationCount(): Promise<{ count: number }> {
  return apiFetch(`/notifications/unread-count`);
}

export function markNotificationRead(id: string): Promise<Notification> {
  return apiFetch(`/notifications/${id}/read`, { method: "POST" });
}

export function markAllNotificationsRead(): Promise<{ updated: number }> {
  return apiFetch(`/notifications/read-all`, { method: "POST" });
}

export type AuditEntry = {
  id: number;
  entityType: string;
  entityId: string;
  action: string;
  statusBefore: string | null;
  statusAfter: string | null;
  actor: string;
  payload: string | null;
  createdAt: string;
};

export function listAuditLog(params: Record<string, unknown>): Promise<PageResponse<AuditEntry>> {
  return apiFetch(`/audit-log${buildQuery({ ...params })}`);
}

/** Télécharge un export CSV avec le jeton en en-tête. */
export async function downloadCsv(kind: "requests" | "orders" | "assets"): Promise<void> {
  const headers: Record<string, string> = {};
  const token = getAccessToken();
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(
    `${process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080/api/v1"}/exports/${kind}.csv`,
    { headers, credentials: "include" },
  );
  if (!response.ok) throw new Error("L'export a échoué.");
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = window.document.createElement("a");
  link.href = url;
  link.download = `export-${kind}.csv`;
  window.document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export function listQuotes(requestId: string): Promise<Quote[]> {
  return apiFetch(`/purchase-requests/${requestId}/quotes`);
}

export function quoteComparison(requestId: string): Promise<QuoteComparison> {
  return apiFetch(`/purchase-requests/${requestId}/quotes/comparison`);
}

export function createQuote(requestId: string, payload: QuotePayload): Promise<Quote> {
  return apiFetch(`/purchase-requests/${requestId}/quotes`, { method: "POST", body: payload });
}

export function deleteQuote(quoteId: string): Promise<void> {
  return apiFetch(`/quotes/${quoteId}`, { method: "DELETE" });
}

export function retainQuote(quoteId: string): Promise<Order> {
  return apiFetch(`/quotes/${quoteId}/retain`, { method: "POST" });
}

export function listOrdersByRequest(requestId: string): Promise<PageResponse<Order>> {
  return apiFetch(`/purchase-orders${buildQuery({ requestId, size: 10 })}`);
}

export type OrderQuery = {
  q?: string;
  status?: string;
  supplierId?: string;
  requestId?: string;
  from?: string;
  to?: string;
  page?: number;
  size?: number;
};

export function listOrders(params: OrderQuery = {}): Promise<PageResponse<Order>> {
  return apiFetch(`/purchase-orders${buildQuery({ ...params })}`);
}

export function sendOrder(orderId: string): Promise<Order> {
  return apiFetch(`/purchase-orders/${orderId}/send`, { method: "POST" });
}

export function confirmOrder(orderId: string): Promise<Order> {
  return apiFetch(`/purchase-orders/${orderId}/confirm`, { method: "POST" });
}

export function cancelOrder(orderId: string, reason?: string): Promise<Order> {
  return apiFetch(`/purchase-orders/${orderId}/cancel`, { method: "POST", body: { reason } });
}

export function closeOrder(orderId: string): Promise<Order> {
  return apiFetch(`/purchase-orders/${orderId}/close`, { method: "POST" });
}

/** Télécharge le bon de commande (le jeton voyage en en-tête, pas en URL). */
export async function downloadOrderDocument(order: Order): Promise<void> {
  const headers: Record<string, string> = {};
  const token = getAccessToken();
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(
    `${process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080/api/v1"}/purchase-orders/${order.id}/document`,
    { headers, credentials: "include" },
  );
  if (!response.ok) {
    throw new Error("Le bon de commande n'a pas pu être généré.");
  }
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = `bon-de-commande-${order.orderNumber}.pdf`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export function getOrder(orderId: string): Promise<Order> {
  return apiFetch(`/purchase-orders/${orderId}`);
}

/** ----------------------------------------------------------------- réceptions */

export type ReceptionPayload = {
  receptionDate: string;
  deliveryNoteNo?: string;
  observations?: string;
  lines: { orderLineId: string; quantityReceived: number; condition?: string; observations?: string }[];
};

export function listReceptions(orderId: string): Promise<Reception[]> {
  return apiFetch(`/purchase-orders/${orderId}/receptions`);
}

export function receiptProgress(orderId: string): Promise<ReceiptProgress> {
  return apiFetch(`/purchase-orders/${orderId}/receipt-progress`);
}

export function createReception(orderId: string, payload: ReceptionPayload): Promise<Reception> {
  return apiFetch(`/purchase-orders/${orderId}/receptions`, { method: "POST", body: payload });
}

/** Télécharge le procès-verbal de réception (jeton en en-tête). */
export async function downloadReceptionDocument(reception: { id: string; receptionNumber: string }): Promise<void> {
  const headers: Record<string, string> = {};
  const token = getAccessToken();
  if (token) headers.Authorization = `Bearer ${token}`;

  const response = await fetch(
    `${process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080/api/v1"}/receptions/${reception.id}/document`,
    { headers, credentials: "include" },
  );
  if (!response.ok) {
    throw new Error("Le procès-verbal n'a pas pu être généré.");
  }
  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = `pv-reception-${reception.receptionNumber}.pdf`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

/** ------------------------------------------------------------------ paramètres */

export type Setting = {
  key: string;
  value: string;
  type: "NUMBER" | "BOOLEAN" | "STRING";
  category: string;
  label: string;
  description: string | null;
  updatedAt: string | null;
  updatedBy: string | null;
};

export function listSettings(): Promise<Setting[]> {
  return apiFetch("/settings");
}

export function updateSetting(key: string, value: string): Promise<Setting> {
  return apiFetch(`/settings/${encodeURIComponent(key)}`, { method: "PUT", body: { value } });
}
