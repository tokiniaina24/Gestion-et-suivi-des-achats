import { expect, test, type Page } from "@playwright/test";

/**
 * Parcours métier complet, de la demande à l'affectation (docs/specs/09 §9.2).
 * Un seul scénario : chaque sprint précédent doit rester démontrable.
 */
test.describe.configure({ mode: "serial" });

const stamp = Date.now().toString().slice(-6);
const subject = `E2E cartouches ${stamp}`;

async function login(page: Page, email: string, password: string) {
  await page.goto("/login");
  await page.fill("#email", email);
  await page.fill("#password", password);
  await page.getByRole("button", { name: "Se connecter" }).click();
  await expect(page).toHaveURL(/\/$/, { timeout: 20_000 });
}

async function logout(page: Page) {
  await page.getByRole("button", { name: "Se déconnecter" }).click();
  await expect(page).toHaveURL(/\/login/, { timeout: 20_000 });
}

test("demande → validation → devis → commande → réception → affectation", async ({ page }) => {
  test.setTimeout(180_000);

  // 1. Le demandeur crée et soumet sa demande.
  await login(page, "demandeur@example.mg", "Demo@2026x");
  await page.goto("/demandes/nouvelle");
  await page.fill("#subject", subject);
  await page.fill("#justification", "Besoin de cartouches pour les imprimantes du service informatique.");
  await page.fill("#estimatedBudget", "400000");
  await page.fill("#line-0-designation", "Cartouche HP 305");
  await page.fill("#line-0-quantity", "4");
  await page.fill("#line-0-price", "100000");
  await page.getByRole("button", { name: "Enregistrer et soumettre" }).click();

  await expect(page).toHaveURL(/\/demandes\/[0-9a-f-]{36}/, { timeout: 20_000 });
  const requestUrl = page.url();
  await expect(page.getByText("En attente de validation").first()).toBeVisible();
  await expect(page.getByText("DA-2026-")).toBeVisible();
  await logout(page);

  // 2. Le responsable approuve la demande depuis sa file d'attente.
  await login(page, "responsable@example.mg", "Demo@2026x");
  await page.goto("/validations");
  const card = page.locator("div", { hasText: subject }).filter({ has: page.getByRole("button", { name: "Approuver" }) }).first();
  await expect(card).toBeVisible({ timeout: 20_000 });
  await card.getByRole("button", { name: "Approuver" }).click();
  await page.fill("#comment", "Besoin justifié, budget conforme.");
  await page.getByRole("button", { name: "Confirmer l'approbation" }).click();
  await expect(page.getByText(/Demande DA-2026-\d{5} validée/)).toBeVisible({ timeout: 20_000 });
  await logout(page);

  // 3. Le gestionnaire saisit un devis puis le retient.
  await login(page, "gestionnaire@example.mg", "Demo@2026x");
  await page.goto(requestUrl);
  await expect(page.getByText("Validée").first()).toBeVisible({ timeout: 20_000 });
  await page.getByRole("button", { name: "Ajouter un devis" }).click();
  const supplierSelect = page.locator("#quote-supplier");
  await supplierSelect.selectOption({ index: 1 });
  await page.fill("#quote-amount", "380000");
  await page.fill("#quote-lead", "7");
  await page.getByRole("button", { name: "Enregistrer le devis" }).click();
  await expect(page.getByText("meilleur prix").first()).toBeVisible({ timeout: 20_000 });

  await page.getByRole("button", { name: "Retenir" }).first().click();
  await page.getByRole("button", { name: "Confirmer et créer la commande" }).click();
  const orderBanner = page.getByText(/BC-2026-\d{4}/).first();
  await expect(orderBanner).toBeVisible({ timeout: 20_000 });
  const orderNumber = (await orderBanner.innerText()).match(/BC-2026-\d{4}/)?.[0];
  expect(orderNumber).toBeTruthy();
  await expect(page.getByText("Commande passée").first()).toBeVisible();

  // 4. La commande est envoyée, confirmée, puis réceptionnée.
  await page.goto("/commandes");
  const orderRow = page.locator("tbody tr", { hasText: orderNumber! });
  await expect(orderRow).toBeVisible({ timeout: 20_000 });
  await orderRow.click();
  await expect(page).toHaveURL(/\/commandes\/[0-9a-f-]{36}/, { timeout: 20_000 });

  await page.getByRole("button", { name: "Envoyer au fournisseur" }).click();
  await expect(page.getByRole("button", { name: "Marquer confirmée" })).toBeVisible({ timeout: 20_000 });
  await page.getByRole("button", { name: "Marquer confirmée" }).click();
  await expect(page.getByRole("button", { name: "Réceptionner" })).toBeVisible({ timeout: 20_000 });
  await page.getByRole("button", { name: "Réceptionner" }).click();
  await page.getByRole("button", { name: /Enregistrer la réception/ }).click();
  await expect(page.getByText(/BR-2026-\d{4}/).first()).toBeVisible({ timeout: 20_000 });
  await expect(page.getByRole("button", { name: "Clôturer" })).toBeVisible({ timeout: 20_000 });

  // 5. Le bien reçu est inventorié et affecté.
  await page.goto("/parc");
  await page.getByRole("button", { name: "Affecter un bien" }).click();
  await page.locator("#assign-line").selectOption({ index: 1 });
  await page.getByRole("button", { name: "Affecter le bien" }).click();
  await expect(page.getByText(/INFO-2026-\d{3}/).first()).toBeVisible({ timeout: 20_000 });

  // 6. Le bien apparaît dans la recherche globale.
  await page.fill("input[aria-label='Recherche globale']", "INFO-2026");
  await page.locator("header form").evaluate((form) => (form as HTMLFormElement).requestSubmit());
  await expect(page).toHaveURL(/\/recherche\?q=INFO-2026/);
  await expect(page.getByText("Résultats rapides")).toBeVisible();
});
