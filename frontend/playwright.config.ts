import { defineConfig } from "@playwright/test";

/**
 * E2E sur l'application démarrée localement (front 3000, back 8080, PostgreSQL).
 * Le Chromium du système est utilisé : aucun téléchargement de navigateur n'est requis.
 */
export default defineConfig({
  testDir: "./e2e",
  timeout: 120_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [["list"]],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? "http://localhost:3000",
    headless: true,
    viewport: { width: 1400, height: 1000 },
    screenshot: "only-on-failure",
    trace: "retain-on-failure",
    launchOptions: {
      executablePath: process.env.CHROMIUM_PATH ?? "/usr/sbin/chromium-browser",
      args: ["--no-sandbox"],
    },
  },
});
