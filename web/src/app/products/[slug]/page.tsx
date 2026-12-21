import { cache } from "react";
import fs from "node:fs";
import path from "node:path";
import type { Metadata } from "next";
import ProductDetailClient from "./ProductDetailClient";
import type { ApiEnvelope, ProductDetail } from "@/lib/api";
import { sanitizeImageSrc } from "@/lib/format";

const SLUG_REGEX = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;
let demoDetailsCache: Record<string, ProductDetail> | null = null;

function loadDemoProductDetails(): Record<string, ProductDetail> | null {
  if (demoDetailsCache) return demoDetailsCache;
  try {
    const filePath = path.join(process.cwd(), "public", "demo-data", "product-details-en.json");
    demoDetailsCache = JSON.parse(fs.readFileSync(filePath, "utf8")) as Record<string, ProductDetail>;
    return demoDetailsCache;
  } catch {
    return null;
  }
}

function getSiteUrl(): string {
  return (process.env.NEXT_PUBLIC_SITE_URL ?? "http://localhost:3000").replace(/\/$/, "");
}

function getApiBase(): string {
  return (process.env.INTERNAL_API_URL ?? process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080").replace(/\/$/, "");
}

function safeImageUrl(raw: string | undefined | null): string | undefined {
  const sanitized = sanitizeImageSrc(raw, "");
  if (!sanitized) return undefined;
  return sanitized.startsWith("/") ? `${getSiteUrl()}${sanitized}` : sanitized;
}

const fetchProductForSeo = cache(async (slug: string): Promise<ProductDetail | null> => {
  if (!SLUG_REGEX.test(slug)) {
    return null;
  }
  if ((process.env.NEXT_PUBLIC_DEMO_MODE ?? "").trim() === "true") {
    const map = loadDemoProductDetails();
    return map?.[slug] ?? null;
  }
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 2500);
  try {
    const res = await fetch(
      `${getApiBase()}/api/v1/products/${encodeURIComponent(slug)}?locale=en`,
      { signal: controller.signal, cache: "no-store" }
    );
    if (!res.ok) return null;
    const envelope = (await res.json()) as ApiEnvelope<ProductDetail>;
    return envelope.success && envelope.data ? envelope.data : null;
  } catch {
    return null;
  } finally {
    clearTimeout(timer);
  }
});

export async function generateMetadata({
  params,
}: {
  params: Promise<{ slug: string }>;
}): Promise<Metadata> {
  const { slug } = await params;
  const product = await fetchProductForSeo(slug);
  if (!product) {
    return {
      title: "Product details",
      alternates: { canonical: `${getSiteUrl()}/products/${encodeURIComponent(slug)}` },
    };
  }
  const canonicalSlug = product.canonicalSlug || slug;
  const canonicalUrl = `${getSiteUrl()}/products/${encodeURIComponent(canonicalSlug)}`;
  const description =
    product.shortDescription?.trim() ||
    product.description?.trim().slice(0, 155) ||
    `Buy ${product.name} from ${product.brand.name} at Zyntro with official warranty and installment plans in Egypt.`;
  const primaryImage = product.gallery.find((m) => m.primary) ?? product.gallery[0];
  const ogImage = safeImageUrl(primaryImage?.url);

  return {
    title: `${product.name} — ${product.brand.name}`,
    description,
    alternates: { canonical: canonicalUrl },
    openGraph: {
      type: "website",
      title: product.name,
      description,
      url: canonicalUrl,
      images: ogImage ? [{ url: ogImage, alt: primaryImage?.alt ?? product.name }] : undefined,
    },
    twitter: {
      card: "summary_large_image",
      title: product.name,
      description,
      images: ogImage ? [ogImage] : undefined,
    },
  };
}

function buildProductJsonLd(product: ProductDetail): Record<string, unknown> {
  const siteUrl = getSiteUrl();
  const canonicalUrl = `${siteUrl}/products/${encodeURIComponent(product.canonicalSlug)}`;
  const primaryImage = product.gallery.find((m) => m.primary) ?? product.gallery[0];
  const imageUrls = product.gallery
    .map((m) => safeImageUrl(m.url))
    .filter((u): u is string => Boolean(u));
  const defaultVariant =
    product.variants.find((v) => v.id === product.defaultSelectedVariantId) ??
    product.variants.find((v) => v.defaultVariant) ??
    product.variants[0];

  const ld: Record<string, unknown> = {
    "@context": "https://schema.org",
    "@type": "Product",
    name: product.name,
    sku: defaultVariant?.sku ?? product.modelNumber ?? product.id,
    brand: {
      "@type": "Brand",
      name: product.brand.name,
    },
    description:
      product.shortDescription ??
      product.description ??
      `${product.name} by ${product.brand.name}`,
    url: canonicalUrl,
  };

  if (imageUrls.length > 0) {
    ld.image = imageUrls;
  } else if (primaryImage?.url) {
    const safe = safeImageUrl(primaryImage.url);
    if (safe) ld.image = [safe];
  }

  if (defaultVariant) {
    ld.offers = {
      "@type": "Offer",
      url: canonicalUrl,
      priceCurrency: "EGP",
      price: defaultVariant.price.toFixed(2),
      availability: defaultVariant.inStock
        ? "https://schema.org/InStock"
        : "https://schema.org/OutOfStock",
      itemCondition: "https://schema.org/NewCondition",
    };
  }

  if (product.ratingSummary && product.ratingSummary.reviewCount > 0) {
    ld.aggregateRating = {
      "@type": "AggregateRating",
      ratingValue: Number(product.ratingSummary.averageRating.toFixed(2)),
      reviewCount: product.ratingSummary.reviewCount,
    };
  }

  return ld;
}

export default async function ProductDetailPage({
  params,
}: {
  params: Promise<{ slug: string }>;
}) {
  const { slug } = await params;
  const product = await fetchProductForSeo(slug);
  const safeJsonLd = product
    ? JSON.stringify(buildProductJsonLd(product)).replace(/</g, "\\u003c")
    : null;

  return (
    <>
      {safeJsonLd && (
        <script
          type="application/ld+json"
          dangerouslySetInnerHTML={{ __html: safeJsonLd }}
        />
      )}
      <ProductDetailClient />
    </>
  );
}
