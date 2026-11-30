/** Formatage d'affichage — l'API renvoie des nombres et des dates ISO. */

const amountFormatter = new Intl.NumberFormat("fr-FR", {
  minimumFractionDigits: 0,
  maximumFractionDigits: 2,
});

/** `12500000` → `12 500 000 Ar` */
export function formatMoney(value: number | null | undefined): string {
  if (value === null || value === undefined || Number.isNaN(value)) return "—";
  return `${amountFormatter.format(value)} Ar`;
}

/** Montant compact pour les graphiques : `12,5 M Ar`. */
export function formatCompactMoney(value: number): string {
  if (Math.abs(value) >= 1_000_000) return `${(value / 1_000_000).toLocaleString("fr-FR", { maximumFractionDigits: 1 })} M Ar`;
  if (Math.abs(value) >= 1_000) return `${(value / 1_000).toLocaleString("fr-FR", { maximumFractionDigits: 0 })} k Ar`;
  return formatMoney(value);
}

const dateFormatter = new Intl.DateTimeFormat("fr-FR", { day: "2-digit", month: "short", year: "numeric" });
const dateTimeFormatter = new Intl.DateTimeFormat("fr-FR", {
  day: "2-digit",
  month: "short",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
});

export function formatDate(iso: string | null | undefined): string {
  if (!iso) return "—";
  const date = new Date(iso);
  return Number.isNaN(date.getTime()) ? "—" : dateFormatter.format(date);
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return "—";
  const date = new Date(iso);
  return Number.isNaN(date.getTime()) ? "—" : dateTimeFormatter.format(date);
}

export function formatNumber(value: number | null | undefined): string {
  if (value === null || value === undefined) return "—";
  return new Intl.NumberFormat("fr-FR").format(value);
}

/** Libellé d'unité lisible (UNITE → unité) pour les tableaux et documents. */
export function unitLabel(unit: string | null | undefined): string {
  if (!unit) return "";
  const labels: Record<string, string> = {
    UNITE: "unité",
    LITRE: "litre",
    METRE: "mètre",
    KG: "kg",
    LOT: "lot",
    JOUR: "jour",
    MOIS: "mois",
    HEURE: "heure",
  };
  return labels[unit] ?? unit.toLowerCase();
}

export function formatPercent(ratio: number | null | undefined): string {
  if (ratio === null || ratio === undefined || Number.isNaN(ratio)) return "—";
  return `${Math.round(ratio * 100)} %`;
}
