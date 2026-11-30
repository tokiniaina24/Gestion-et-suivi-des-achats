import { apiFetch } from "./client";
import type { UserSummary } from "./types";

export type AuthResponse = {
  accessToken: string;
  expiresIn: number;
  user: UserSummary;
};

/** Le refresh token voyage uniquement dans le cookie HttpOnly. */
export function login(email: string, password: string): Promise<AuthResponse> {
  return apiFetch<AuthResponse>("/auth/login", {
    method: "POST",
    body: { email, password },
  });
}

export function refreshSession(): Promise<AuthResponse> {
  return apiFetch<AuthResponse>("/auth/refresh", { method: "POST" });
}

export function logoutSession(): Promise<void> {
  return apiFetch<void>("/auth/logout", { method: "POST" });
}

export function currentUser(): Promise<UserSummary> {
  return apiFetch<UserSummary>("/auth/me");
}

export function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  return apiFetch<void>("/auth/change-password", {
    method: "POST",
    body: { currentPassword, newPassword },
  });
}
