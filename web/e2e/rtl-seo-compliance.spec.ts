import { test, expect } from "@playwright/test";
import { fetchFirstProductSlug } from "./helpers/api";

test.describe("Arabic RTL, SEO, and store compliance routes", () => {
  test("Arabic RTL renders dir=rtl with Western digits only", async ({ page }) => {
    await page.goto("/");

    const langBtn = page.getByRole("button", { name: /switch language/i }).first();
    await expect(langBtn).toBeVisible({ timeout: 15_000 });
    await langBtn.click();

    await expect(page.locator("html")).toHaveAttribute("dir", "rtl");
    await expect(page.locator("html")).toHaveAttribute("lang", "ar");

    const visibleText = await page.locator("body").innerText();
    expect(visibleText).not.toMatch(/[٠-٩]/);
  });

  test("SEO metadata, JSON-LD, legal routes, and well-known manifests respond cleanly", async ({
    page,
    request,
  }) => {
    const slug = await fetchFirstProductSlug(request);

    // SSR product page JSON-LD check
    const pdpRes = await request.get(`/products/${slug}`);
    expect(pdpRes.status()).toBe(200);
    const pdpHtml = await pdpRes.text();
    expect(pdpHtml).toContain('application/ld+json');
    expect(pdpHtml).toContain('"@type":"Product"');
    expect(pdpHtml).toContain('"priceCurrency":"EGP"');

    // robots.txt & sitemap.xml
    const robotsRes = await request.get("/robots.txt");
    expect(robotsRes.status()).toBe(200);
    expect(await robotsRes.text()).toContain("sitemap.xml");

    const sitemapRes = await request.get("/sitemap.xml");
    expect(sitemapRes.status()).toBe(200);
    const sitemapXml = await sitemapRes.text();
    expect(sitemapXml).toContain("/privacy");
    expect(sitemapXml).toContain(`/products/${slug}`);

    // Universal Links & App Links manifests
    const assetLinksRes = await request.get("/.well-known/assetlinks.json");
    expect(assetLinksRes.status()).toBe(200);
    expect(assetLinksRes.headers()["content-type"]).toContain("application/json");
    expect(Array.isArray(await assetLinksRes.json())).toBe(true);

    const aasaRes = await request.get("/.well-known/apple-app-site-association");
    expect(aasaRes.status()).toBe(200);
    expect(aasaRes.headers()["content-type"]).toContain("application/json");
    const aasaJson = (await aasaRes.json()) as { applinks?: unknown };
    expect(aasaJson.applinks).toBeTruthy();

    // Privacy & Terms pages render properly
    await page.goto("/privacy");
    await expect(page.locator("h1")).toContainText(/Privacy Policy/i);
    await page.goto("/terms");
    await expect(page.locator("h1")).toContainText(/Terms of Service/i);
  });
});
