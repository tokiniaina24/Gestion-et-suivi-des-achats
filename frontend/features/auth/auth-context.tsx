"use client";

import { useRouter } from "next/navigation";
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { login as loginRequest, logoutSession, refreshSession } from "@/lib/api/auth";
import { setAccessToken, setRefreshHandler } from "@/lib/api/client";
import type { UserSummary } from "@/lib/api/types";

type AuthStatus = "loading" | "authenticated" | "anonymous";

type AuthContextValue = {
  user: UserSummary | null;
  status: AuthStatus;
  login: (email: string, password: string) => Promise<UserSummary>;
  logout: () => Promise<void>;
  hasRole: (...roles: string[]) => boolean;
};

const AuthContext = createContext<AuthContextValue | null>(null);

/**
 * Session côté client :
 * - l'access token ne vit qu'en mémoire (rien dans localStorage) ;
 * - au chargement, un `POST /auth/refresh` s'appuie sur le cookie HttpOnly ;
 * - le refresh silencieux est aussi déclenché par le client API sur un 401.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const router = useRouter();
  const [user, setUser] = useState<UserSummary | null>(null);
  const [status, setStatus] = useState<AuthStatus>("loading");
  const inFlight = useRef<Promise<string | null> | null>(null);

  const silentRefresh = useCallback(async (): Promise<string | null> => {
    if (inFlight.current) {
      return inFlight.current;
    }
    inFlight.current = (async () => {
      try {
        const session = await refreshSession();
        setAccessToken(session.accessToken);
        setUser(session.user);
        setStatus("authenticated");
        return session.accessToken;
      } catch {
        setAccessToken(null);
        setUser(null);
        setStatus("anonymous");
        return null;
      } finally {
        inFlight.current = null;
      }
    })();
    return inFlight.current;
  }, []);

  useEffect(() => {
    void silentRefresh();
  }, [silentRefresh]);

  useEffect(() => {
    setRefreshHandler(silentRefresh);
    return () => setRefreshHandler(null);
  }, [silentRefresh]);

  const login = useCallback(async (email: string, password: string) => {
    const session = await loginRequest(email, password);
    setAccessToken(session.accessToken);
    setUser(session.user);
    setStatus("authenticated");
    return session.user;
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutSession();
    } finally {
      setAccessToken(null);
      setUser(null);
      setStatus("anonymous");
      router.replace("/login");
    }
  }, [router]);

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      status,
      login,
      logout,
      hasRole: (...roles: string[]) => Boolean(user?.roles.some((role) => roles.includes(role))),
    }),
    [user, status, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth doit être utilisé dans un AuthProvider");
  }
  return context;
}
