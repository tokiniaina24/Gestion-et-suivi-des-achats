import type { ApiProblem, PaginationQuery } from "./types";

const API_URL = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080/api/v1";

/**
 * Jeton d'accès conservé en mémoire uniquement (pas de localStorage) :
 * il est re-obtenu par `POST /auth/refresh` au chargement (sprint S1).
 */
let accessToken: string | null = null;

export function setAccessToken(token: string | null): void {
  accessToken = token;
}

export function getAccessToken(): string | null {
  return accessToken;
}

/** Fourni par `AuthProvider` : tente un refresh silencieux, renvoie le nouveau jeton. */
let refreshHandler: (() => Promise<string | null>) | null = null;

export function setRefreshHandler(handler: (() => Promise<string | null>) | null): void {
  refreshHandler = handler;
}

/** Erreur HTTP normalisée à partir du `problem+json` du backend. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: Record<string, string>;
  readonly traceId?: string;

  constructor(status: number, code: string, message: string, fieldErrors: Record<string, string> = {}, traceId?: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
    this.traceId = traceId;
  }
}

function fallbackMessage(status: number): string {
  if (status === 401) return "Votre session a expiré. Reconnectez-vous.";
  if (status === 403) return "Vous n'avez pas les droits pour cette action.";
  if (status === 404) return "Élément introuvable ou hors de votre périmètre.";
  if (status === 409) return "Cette action entre en conflit avec l'état actuel des données.";
  if (status === 422) return "Les données envoyées ne sont pas acceptées par le serveur.";
  if (status >= 500) return "Le service est momentanément indisponible.";
  return "La requête a échoué.";
}

async function toApiError(response: Response): Promise<ApiError> {
  let problem: Partial<ApiProblem> = {};
  try {
    problem = (await response.json()) as Partial<ApiProblem>;
  } catch {
    // Corps vide ou non JSON : on garde le message de repli.
  }
  return new ApiError(
    response.status,
    problem.code ?? `HTTP_${response.status}`,
    problem.detail ?? problem.title ?? fallbackMessage(response.status),
    problem.fieldErrors ?? {},
    problem.traceId,
  );
}

type RequestOptions = Omit<RequestInit, "body"> & { body?: unknown };

function send(path: string, options: RequestOptions): Promise<Response> {
  const { body, headers, ...rest } = options;
  const isFormData = body instanceof FormData;
  const authorization: Record<string, string> = accessToken ? { Authorization: `Bearer ${accessToken}` } : {};

  return fetch(`${API_URL}${path}`, {
    ...rest,
    credentials: "include",
    headers: {
      ...(isFormData ? {} : { "Content-Type": "application/json" }),
      ...authorization,
      ...(headers as Record<string, string> | undefined),
    },
    body: isFormData ? body : body === undefined ? undefined : JSON.stringify(body),
  });
}

/**
 * Appel typé à l'API ; lève une `ApiError` en cas d'échec.
 * Sur un 401 alors qu'un jeton était présent, tente un refresh unique puis
 * rejoue la requête (jamais sur `/auth/login` ni `/auth/refresh`).
 */
export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  let response = await send(path, options);

  const canRetry =
    response.status === 401 &&
    accessToken !== null &&
    refreshHandler !== null &&
    !path.startsWith("/auth/refresh") &&
    !path.startsWith("/auth/login");

  if (canRetry) {
    const renewed = await refreshHandler!();
    if (renewed) {
      response = await send(path, options);
    }
  }

  if (!response.ok) {
    throw await toApiError(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

/** Construit une query string en ignorant les valeurs vides. */
export function buildQuery(params: Record<string, unknown>): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value === undefined || value === null || value === "") continue;
    search.set(key, String(value));
  }
  const query = search.toString();
  return query ? `?${query}` : "";
}

export function paginationQuery({ page = 0, size = 20, sort }: PaginationQuery): string {
  return buildQuery({ page, size, sort });
}
