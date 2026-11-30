import { NextResponse, type NextRequest } from "next/server";

/**
 * Garde de navigation (ex-middleware, renommé `proxy` en Next 16).
 *
 * Ce contrôle ne vérifie que la **présence** du cookie de session : la
 * sécurité réelle est appliquée par l'API (JWT + rôles). Il évite simplement
 * d'afficher un écran vide à un visiteur anonyme.
 */
const PUBLIC_PATHS = ["/login"];

export function proxy(request: NextRequest) {
  const { pathname } = request.nextUrl;

  if (PUBLIC_PATHS.some((path) => pathname === path || pathname.startsWith(`${path}/`))) {
    return NextResponse.next();
  }

  if (!request.cookies.has("refresh_token")) {
    const loginUrl = request.nextUrl.clone();
    loginUrl.pathname = "/login";
    loginUrl.search = "";
    if (pathname !== "/") {
      loginUrl.searchParams.set("next", pathname);
    }
    return NextResponse.redirect(loginUrl);
  }

  return NextResponse.next();
}

export const config = {
  matcher: ["/((?!_next/static|_next/image|favicon.ico|.*\\.(?:svg|png|jpg|jpeg|webp|ico)$).*)"],
};
