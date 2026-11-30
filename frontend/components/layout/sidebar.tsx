"use client";

import {
  Book02Icon,
  Building06Icon,
  ChartLineData01Icon,
  ClipboardCheckIcon,
  File02Icon,
  Layers01Icon,
  PackageIcon,
  Search01Icon,
  Settings01Icon,
  ShoppingCart01Icon,
  TruckDeliveryIcon,
  UserMultiple02Icon,
} from "@hugeicons/core-free-icons";
import { HugeiconsIcon } from "@hugeicons/react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { Badge } from "@/components/ui/badge";
import { cn } from "@/lib/utils";

type NavItem = {
  label: string;
  href: string;
  icon: typeof File02Icon;
  /** Sprint de livraison — tant qu'il est futur, l'entrée est inactive. */
  sprint: string;
  ready: boolean;
};

type NavSection = { title: string; items: NavItem[] };

const sections: NavSection[] = [
  {
    title: "Pilotage",
    items: [
      { label: "Tableau de bord", href: "/", icon: ChartLineData01Icon, sprint: "S0", ready: true },
      { label: "Demandes", href: "/demandes", icon: File02Icon, sprint: "S3", ready: true },
      { label: "Validations", href: "/validations", icon: ClipboardCheckIcon, sprint: "S4", ready: true },
      { label: "Commandes", href: "/commandes", icon: ShoppingCart01Icon, sprint: "S6", ready: true },
      { label: "Parc", href: "/parc", icon: PackageIcon, sprint: "S8", ready: true },
    ],
  },
  {
    title: "Référentiels",
    items: [
      { label: "Fournisseurs", href: "/fournisseurs", icon: TruckDeliveryIcon, sprint: "S2", ready: true },
      { label: "Articles", href: "/references/articles", icon: Book02Icon, sprint: "S2", ready: true },
      { label: "Catégories", href: "/references/categories", icon: Layers01Icon, sprint: "S2", ready: true },
      { label: "Recherche", href: "/recherche", icon: Search01Icon, sprint: "S10", ready: true },
    ],
  },
  {
    title: "Administration",
    items: [
      {
        label: "Utilisateurs",
        href: "/administration/utilisateurs",
        icon: UserMultiple02Icon,
        sprint: "S2",
        ready: true,
      },
      { label: "Agences & services", href: "/administration/agences", icon: Building06Icon, sprint: "S2", ready: true },
      { label: "Journal d'audit", href: "/administration/journal", icon: File02Icon, sprint: "S10", ready: true },
      { label: "Paramètres", href: "/administration/parametres", icon: Settings01Icon, sprint: "S10", ready: true },
    ],
  },
];

// (aucun repli nécessaire : `TruckDeliveryIcon` est fourni par le jeu gratuit)

export function Sidebar() {
  const pathname = usePathname();

  return (
    <aside className="sticky top-0 hidden h-dvh w-60 shrink-0 flex-col border-r border-sidebar-border bg-sidebar md:flex">
      <div className="flex h-14 items-center gap-2 border-b border-sidebar-border px-4">
        <div className="grid size-7 place-items-center rounded-md bg-primary text-primary-foreground text-xs font-semibold">
          GA
        </div>
        <div className="min-w-0">
          <p className="truncate text-xs font-semibold">Gestion des achats</p>
          <p className="truncate text-[0.625rem] text-muted-foreground">Suivi &amp; acquisitions</p>
        </div>
      </div>

      <nav className="flex-1 overflow-y-auto px-2 py-4">
        {sections.map((section) => (
          <div key={section.title} className="mb-5">
            <p className="px-2 pb-1.5 text-[0.625rem] font-medium tracking-wide text-muted-foreground uppercase">
              {section.title}
            </p>
            <ul className="flex flex-col gap-0.5">
              {section.items.map((item) => {
                const active = pathname === item.href;
                const content = (
                  <>
                    <HugeiconsIcon icon={item.icon} className="size-4 shrink-0" strokeWidth={1.8} />
                    <span className="truncate">{item.label}</span>
                    {!item.ready ? (
                      <Badge variant="secondary" className="ml-auto text-[0.5625rem]">
                        {item.sprint}
                      </Badge>
                    ) : null}
                  </>
                );

                return (
                  <li key={item.href}>
                    {item.ready ? (
                      <Link
                        href={item.href}
                        aria-current={active ? "page" : undefined}
                        className={cn(
                          "flex h-8 items-center gap-2 rounded-md px-2 text-xs transition-colors",
                          active
                            ? "bg-sidebar-accent font-medium text-sidebar-accent-foreground"
                            : "text-muted-foreground hover:bg-sidebar-accent/60 hover:text-sidebar-accent-foreground",
                        )}
                      >
                        {content}
                      </Link>
                    ) : (
                      <span
                        aria-disabled="true"
                        className="flex h-8 cursor-not-allowed items-center gap-2 rounded-md px-2 text-xs text-muted-foreground/50"
                      >
                        {content}
                      </span>
                    )}
                  </li>
                );
              })}
            </ul>
          </div>
        ))}
      </nav>

      <div className="border-t border-sidebar-border px-4 py-3">
        <p className="text-[0.625rem] text-muted-foreground">Sprint S11 — recette & durcissement</p>
      </div>
    </aside>
  );
}
