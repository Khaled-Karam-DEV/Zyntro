import { test, expect } from "@playwright/test";
import { ADMIN_EMAIL, ADMIN_PASSWORD } from "./helpers/api";

test.describe("Admin console journey", () => {
  test("SUPER_ADMIN login, health strip, catalog, orders, and audit logs", async ({ page }) => {
    test.skip(!ADMIN_EMAIL || !ADMIN_PASSWORD, "Set E2E_ADMIN_EMAIL and E2E_ADMIN_PASSWORD to run admin E2E.");
    await page.goto("/login");
    await page.locator('input[type="email"]').fill(ADMIN_EMAIL);
    await page.locator('input[type="password"]').fill(ADMIN_PASSWORD);
    await page.getByRole("button", { name: /^sign in$/i }).click();
    await page.waitForURL("**/account", { timeout: 15_000 });

    await page.goto("/admin");
    await expect(page.locator("main")).toContainText(/Overview|Health|PostgreSQL/i, { timeout: 15_000 });
    await expect(page.locator("body")).not.toContainText(/Access Restricted/i);

    await page.goto("/admin/catalog");
    await expect(page.locator("main")).toContainText(/Categories|Products/i, { timeout: 15_000 });

    await page.goto("/admin/orders");
    await expect(page.locator("main")).toBeVisible({ timeout: 15_000 });

    await page.goto("/admin/audit-logs");
    await expect(page.locator("main")).toContainText(/Audit/i, { timeout: 15_000 });
  });
});
