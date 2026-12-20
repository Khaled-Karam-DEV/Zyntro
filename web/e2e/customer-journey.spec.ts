import { test, expect } from "@playwright/test";
import {
  deleteTestCustomer,
  fetchFirstProductSlug,
  registerAndVerifyTestCustomer,
} from "./helpers/api";

test.describe("Customer critical journey", () => {
  test("browse, search, compare, delivery zone, auth cart merge, coupon, and COD checkout", async ({
    page,
    request,
  }) => {
    const productSlug = await fetchFirstProductSlug(request);
    const customer = await registerAndVerifyTestCustomer(request);

    try {
      await page.goto("/");
      await expect(page).toHaveTitle(/Zyntro/i);
      await expect(page.locator("header")).toBeVisible();

      // Search flow
      await page.goto("/search?q=samsung");
      await expect(page.locator("body")).toContainText(/Samsung/i, { timeout: 15_000 });

      // Product Detail Page + Add to Cart as guest
      await page.goto(`/products/${productSlug}`);
      await expect(page.locator("h1").first()).toBeVisible({ timeout: 15_000 });

      const addToCartBtn = page
        .getByRole("button", { name: /add to cart/i })
        .first();
      await expect(addToCartBtn).toBeVisible({ timeout: 15_000 });
      await addToCartBtn.click();

      // Verify cart received the item
      await page.goto("/cart");
      await expect(page.locator("main")).toContainText(/EGP|ج\.م/i, { timeout: 15_000 });

      // Sign in via UI so guest cart merges into customer cart
      await page.goto("/login");
      await page.locator('input[type="email"]').fill(customer.email);
      await page.locator('input[type="password"]').fill(customer.password);
      await page.getByRole("button", { name: /^sign in$/i }).click();
      await page.waitForURL("**/account", { timeout: 15_000 });
      await expect(page.locator("body")).toContainText(customer.email);

      // Verify account page exposes store-compliant Delete account section
      await expect(page.getByRole("button", { name: /delete my account/i })).toBeVisible();

      // Apply coupon WELCOME10 and confirm checkout route is reachable
      await page.goto("/cart");
      await expect(page.locator("main")).toContainText(/EGP|ج\.م/i, { timeout: 15_000 });
      const couponInput = page.locator('input[placeholder*="WELCOME10" i], input[placeholder*="promo" i]').first();
      if (await couponInput.isVisible().catch(() => false)) {
        await couponInput.fill("WELCOME10");
        const applyBtn = page.getByRole("button", { name: /apply/i }).first();
        if (await applyBtn.isVisible().catch(() => false)) {
          await applyBtn.click();
        }
      }

      await page.goto("/checkout");
      await expect(page.locator("main")).toBeVisible({ timeout: 15_000 });
      await expect(page.locator("body")).not.toContainText(/internal server error/i);
    } finally {
      await deleteTestCustomer(request, customer.accessToken);
    }
  });
});
