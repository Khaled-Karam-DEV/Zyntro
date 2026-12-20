import type { MetadataRoute } from "next";

export const dynamic = "force-dynamic";

interface ProductListResponse {
  success?: boolean;
  data?: {
    items?: Array<{ slug?: string; canonicalSlug?: string }>;
    totalPages?: number;
  };
}

interface CategoryNode {
  slug?: string;
  children?: CategoryNode[];
}

interface CategoryTreeResponse {
  success?: boolean;
  data?: CategoryNode[];
}

function collectCategorySlugs(nodes: CategoryNode[], out: Set<string>): void {
  for (const node of nodes) {
    if (node.slug) out.add(node.slug);
    if (Array.isArray(node.children)) {
      collectCategorySlugs(node.children, out);
    }
  }
}

async function fetchJsonWithTimeout<T>(url: string, timeoutMs = 2500): Promise<T | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const res = await fetch(url, { signal: controller.signal, cache: "no-store" });
    if (!res.ok) return null;
    return (await res.json()) as T;
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
}

export default async function sitemap(): Promise<MetadataRoute.Sitemap> {
  const siteUrl = (process.env.NEXT_PUBLIC_SITE_URL ?? "http://localhost:3000").replace(/\/$/, "");
  const apiBase = (process.env.INTERNAL_API_URL ?? process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080").replace(/\/$/, "");
  const now = new Date();

  const entries: MetadataRoute.Sitemap = [
    { url: `${siteUrl}/`, lastModified: now, changeFrequency: "daily", priority: 1 },
    { url: `${siteUrl}/categories`, lastModified: now, changeFrequency: "daily", priority: 0.9 },
    { url: `${siteUrl}/search`, lastModified: now, changeFrequency: "daily", priority: 0.8 },
    { url: `${siteUrl}/compare`, lastModified: now, changeFrequency: "weekly", priority: 0.6 },
    { url: `${siteUrl}/privacy`, lastModified: now, changeFrequency: "monthly", priority: 0.3 },
    { url: `${siteUrl}/terms`, lastModified: now, changeFrequency: "monthly", priority: 0.3 },
  ];

  const [catRes, firstProducts] = await Promise.all([
    fetchJsonWithTimeout<CategoryTreeResponse>(`${apiBase}/api/v1/catalog/categories/tree?locale=en`),
    fetchJsonWithTimeout<ProductListResponse>(`${apiBase}/api/v1/products?page=0&size=48&locale=en`),
  ]);

  if (catRes?.success && Array.isArray(catRes.data)) {
    const catSlugs = new Set<string>();
    collectCategorySlugs(catRes.data, catSlugs);
    for (const slug of catSlugs) {
      entries.push({
        url: `${siteUrl}/categories?dept=${encodeURIComponent(slug)}`,
        lastModified: now,
        changeFrequency: "weekly",
        priority: 0.75,
      });
    }
  }

  const productSlugs = new Set<string>();
  const addProducts = (res: ProductListResponse | null) => {
    for (const item of res?.data?.items ?? []) {
      const s = item.canonicalSlug ?? item.slug;
      if (s && /^[a-z0-9]+(?:-[a-z0-9]+)*$/.test(s)) {
        productSlugs.add(s);
      }
    }
  };
  addProducts(firstProducts);

  const totalPages = Math.min(Math.max(firstProducts?.data?.totalPages ?? 1, 1), 25);
  if (totalPages > 1) {
    const pageIndices = Array.from({ length: totalPages - 1 }, (_, i) => i + 1);
    const restPages = await Promise.all(
      pageIndices.map((p) =>
        fetchJsonWithTimeout<ProductListResponse>(`${apiBase}/api/v1/products?page=${p}&size=48&locale=en`)
      )
    );
    for (const page of restPages) addProducts(page);
  }

  for (const slug of productSlugs) {
    entries.push({
      url: `${siteUrl}/products/${encodeURIComponent(slug)}`,
      lastModified: now,
      changeFrequency: "daily",
      priority: 0.85,
    });
  }

  return entries;
}
