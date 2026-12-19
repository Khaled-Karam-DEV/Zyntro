"use client";

import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { useApp } from "@/context/AppContext";
import { CatalogCategoryNode, zyntroApi } from "@/lib/api";
import { sanitizeImageSrc } from "@/lib/format";

export const MAX_COMPARE_ITEMS = 4;
const STORAGE_KEY = "zyntro_compare_v1";

export interface CompareTrayItem {
  slug: string;
  name: string;
  imageUrl?: string | null;
  categorySlug: string;
  categoryName: string;
  priceEgp: number;
}

export interface CompareCategoryGroup {
  groupKey: string;
  groupLabel: string;
  groupCategorySlug: string;
}

export interface CompareConflict {
  currentCategoryName: string;
  incoming: CompareTrayItem;
}

const FALLBACK_CATEGORY_GROUPS: Record<string, CompareCategoryGroup> = {
  phones: { groupKey: "cat:phones", groupLabel: "Phones", groupCategorySlug: "phones" },
  "flagship-phones": { groupKey: "cat:phones", groupLabel: "Phones", groupCategorySlug: "phones" },
  "5g-flagships": { groupKey: "cat:phones", groupLabel: "Phones", groupCategorySlug: "phones" },
  smartwatches: { groupKey: "cat:smartwatches", groupLabel: "Smartwatches", groupCategorySlug: "smartwatches" },
  laptops: { groupKey: "cat:laptops", groupLabel: "Laptops", groupCategorySlug: "laptops" },
  ultrabooks: { groupKey: "cat:laptops", groupLabel: "Laptops", groupCategorySlug: "laptops" },
  "gaming-laptops": { groupKey: "cat:laptops", groupLabel: "Laptops", groupCategorySlug: "laptops" },
  "apple-silicon": { groupKey: "cat:laptops", groupLabel: "Laptops", groupCategorySlug: "laptops" },
  tvs: { groupKey: "cat:tvs", groupLabel: "TVs", groupCategorySlug: "tvs" },
  "oled-tvs": { groupKey: "cat:tvs", groupLabel: "TVs", groupCategorySlug: "tvs" },
  "qled-tvs": { groupKey: "cat:tvs", groupLabel: "TVs", groupCategorySlug: "tvs" },
  "65-inch-oled": { groupKey: "cat:tvs", groupLabel: "TVs", groupCategorySlug: "tvs" },
  refrigerators: { groupKey: "cat:refrigerators", groupLabel: "Refrigerators", groupCategorySlug: "refrigerators" },
  "inverter-fridges": { groupKey: "cat:refrigerators", groupLabel: "Refrigerators", groupCategorySlug: "refrigerators" },
  microwaves: { groupKey: "cat:microwaves", groupLabel: "Microwaves", groupCategorySlug: "microwaves" },
  audio: { groupKey: "cat:audio", groupLabel: "Audio", groupCategorySlug: "audio" },
  "wireless-earbuds": { groupKey: "cat:audio", groupLabel: "Audio", groupCategorySlug: "audio" },
  "anc-earbuds": { groupKey: "cat:audio", groupLabel: "Audio", groupCategorySlug: "audio" },
  "smart-speakers": { groupKey: "cat:audio", groupLabel: "Audio", groupCategorySlug: "audio" },
  gaming: { groupKey: "cat:gaming", groupLabel: "Gaming", groupCategorySlug: "gaming" },
  consoles: { groupKey: "cat:gaming", groupLabel: "Gaming", groupCategorySlug: "gaming" },
  "ps5-bundles": { groupKey: "cat:gaming", groupLabel: "Gaming", groupCategorySlug: "gaming" },
  controllers: { groupKey: "cat:gaming", groupLabel: "Gaming", groupCategorySlug: "gaming" },
};

function buildCategoryGroupMap(
  nodes: CatalogCategoryNode[],
  parentTemplateId: string | null = null,
  parentOwnerName: string | null = null,
  parentOwnerSlug: string | null = null,
  acc: Record<string, CompareCategoryGroup> = {}
): Record<string, CompareCategoryGroup> {
  for (const node of nodes) {
    const slug = (node.slug ?? "").trim().toLowerCase();
    const ownTpl = node.specTemplateId && node.specTemplateId.trim().length > 0
      ? node.specTemplateId.trim()
      : null;
    const effectiveTpl = ownTpl ?? parentTemplateId;
    const ownerName = ownTpl ? node.name : (parentOwnerName ?? node.name);
    const ownerSlug = ownTpl ? slug : (parentOwnerSlug ?? slug);
    if (slug) {
      acc[slug] = {
        groupKey: effectiveTpl ? `tpl:${effectiveTpl}` : `cat:${slug}`,
        groupLabel: ownerName || slug,
        groupCategorySlug: ownerSlug || slug,
      };
    }
    if (Array.isArray(node.children) && node.children.length > 0) {
      buildCategoryGroupMap(node.children, effectiveTpl, ownerName, ownerSlug, acc);
    }
  }
  return acc;
}

interface CompareContextValue {
  items: CompareTrayItem[];
  isInCompare: (slug?: string | null) => boolean;
  resolveCompareGroup: (categorySlug?: string | null, fallbackName?: string) => CompareCategoryGroup;
  toggleItem: (item: CompareTrayItem) => "added" | "removed" | "conflict" | "max";
  addItem: (item: CompareTrayItem) => void;
  removeItem: (slug: string) => void;
  clearAll: () => void;
  pendingConflict: CompareConflict | null;
  confirmConflict: () => void;
  dismissConflict: () => void;
  maxReachedWarning: boolean;
  dismissMaxWarning: () => void;
  compareHref: string;
}

const CompareContext = createContext<CompareContextValue | null>(null);

function sanitizeStoredItems(raw: string | null): CompareTrayItem[] {
  if (!raw) return [];
  try {
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    const seen = new Set<string>();
    const out: CompareTrayItem[] = [];
    for (const entry of parsed) {
      if (!entry || typeof entry.slug !== "string" || !entry.slug.trim()) continue;
      const slug = entry.slug.trim().toLowerCase();
      if (seen.has(slug)) continue;
      seen.add(slug);
      out.push({
        slug,
        name: typeof entry.name === "string" ? entry.name : slug,
        imageUrl:
          typeof entry.imageUrl === "string"
            ? sanitizeImageSrc(entry.imageUrl, "") || null
            : null,
        categorySlug: typeof entry.categorySlug === "string" ? entry.categorySlug : "",
        categoryName: typeof entry.categoryName === "string" ? entry.categoryName : "",
        priceEgp: typeof entry.priceEgp === "number" && Number.isFinite(entry.priceEgp) ? entry.priceEgp : 0,
      });
      if (out.length >= MAX_COMPARE_ITEMS) break;
    }
    return out;
  } catch {
    return [];
  }
}

export function CompareProvider({ children }: { children: React.ReactNode }) {
  const { locale } = useApp();
  const [items, setItems] = useState<CompareTrayItem[]>([]);
  const [hydrated, setHydrated] = useState(false);
  const [categoryGroups, setCategoryGroups] = useState<Record<string, CompareCategoryGroup>>({});
  const [pendingConflict, setPendingConflict] = useState<CompareConflict | null>(null);
  const [maxReachedWarning, setMaxReachedWarning] = useState(false);
  const skipNextPersistRef = useRef(false);

  useEffect(() => {
    setItems(sanitizeStoredItems(localStorage.getItem(STORAGE_KEY)));
    setHydrated(true);
  }, []);

  useEffect(() => {
    let active = true;
    zyntroApi
      .getCatalogCategoryTree(locale)
      .then((res) => {
        if (active && Array.isArray(res.data)) {
          setCategoryGroups(buildCategoryGroupMap(res.data));
        }
      })
      .catch(() => {
        // Keep deterministic fallback map when offline.
      });
    return () => {
      active = false;
    };
  }, [locale]);

  useEffect(() => {
    if (!hydrated) return;
    if (skipNextPersistRef.current) {
      skipNextPersistRef.current = false;
      return;
    }
    try {
      const serialized = JSON.stringify(items);
      if (localStorage.getItem(STORAGE_KEY) !== serialized) {
        localStorage.setItem(STORAGE_KEY, serialized);
      }
    } catch {
      // Ignore quota/storage errors in private browsing.
    }
  }, [items, hydrated]);

  useEffect(() => {
    const handleStorage = (event: StorageEvent) => {
      if (event.storageArea !== window.localStorage) return;
      if (event.key !== null && event.key !== STORAGE_KEY) return;
      skipNextPersistRef.current = true;
      setItems(event.key === null ? [] : sanitizeStoredItems(event.newValue));
      setPendingConflict(null);
      setMaxReachedWarning(false);
    };
    window.addEventListener("storage", handleStorage);
    return () => window.removeEventListener("storage", handleStorage);
  }, []);

  useEffect(() => {
    if (!maxReachedWarning) return;
    const timer = setTimeout(() => setMaxReachedWarning(false), 3200);
    return () => clearTimeout(timer);
  }, [maxReachedWarning]);

  const resolveCompareGroup = useCallback(
    (categorySlug?: string | null, fallbackName?: string): CompareCategoryGroup => {
      const slug = (categorySlug ?? "").trim().toLowerCase();
      if (slug && categoryGroups[slug]) {
        return categoryGroups[slug];
      }
      if (slug && FALLBACK_CATEGORY_GROUPS[slug]) {
        return FALLBACK_CATEGORY_GROUPS[slug];
      }
      return {
        groupKey: slug ? `cat:${slug}` : "cat:unknown",
        groupLabel: fallbackName || slug || "",
        groupCategorySlug: slug,
      };
    },
    [categoryGroups]
  );

  const isInCompare = useCallback(
    (slug?: string | null) => {
      if (!slug) return false;
      const normalized = slug.trim().toLowerCase();
      return items.some((i) => i.slug === normalized);
    },
    [items]
  );

  const toggleItem = useCallback(
    (rawItem: CompareTrayItem): "added" | "removed" | "conflict" | "max" => {
      const item: CompareTrayItem = {
        ...rawItem,
        slug: rawItem.slug.trim().toLowerCase(),
      };
      if (!item.slug) return "max";

      if (items.some((i) => i.slug === item.slug)) {
        setItems((prev) => prev.filter((i) => i.slug !== item.slug));
        setMaxReachedWarning(false);
        return "removed";
      }

      if (items.length >= MAX_COMPARE_ITEMS) {
        setMaxReachedWarning(true);
        return "max";
      }

      const first = items[0];
      if (first) {
        const currentGroup = resolveCompareGroup(first.categorySlug, first.categoryName);
        const incomingGroup = resolveCompareGroup(item.categorySlug, item.categoryName);
        if (
          currentGroup.groupKey !== "cat:unknown" &&
          incomingGroup.groupKey !== "cat:unknown" &&
          currentGroup.groupKey !== incomingGroup.groupKey
        ) {
          setPendingConflict({
            currentCategoryName: currentGroup.groupLabel || first.categoryName || first.categorySlug,
            incoming: {
              ...item,
              categoryName: incomingGroup.groupLabel || item.categoryName,
            },
          });
          return "conflict";
        }
      }

      setItems((prev) => [...prev, item]);
      setPendingConflict(null);
      return "added";
    },
    [items, resolveCompareGroup]
  );

  const addItem = useCallback((rawItem: CompareTrayItem) => {
    const slug = rawItem.slug.trim().toLowerCase();
    if (!slug) return;
    const item: CompareTrayItem = {
      ...rawItem,
      slug,
      imageUrl: rawItem.imageUrl ? sanitizeImageSrc(rawItem.imageUrl, "") || null : null,
    };
    setItems((prev) => {
      if (prev.some((i) => i.slug === slug) || prev.length >= MAX_COMPARE_ITEMS) {
        return prev;
      }
      return [...prev, item];
    });
    setPendingConflict(null);
    setMaxReachedWarning(false);
  }, []);

  const removeItem = useCallback((slug: string) => {
    const normalized = slug.trim().toLowerCase();
    setItems((prev) => prev.filter((i) => i.slug !== normalized));
    setMaxReachedWarning(false);
  }, []);

  const clearAll = useCallback(() => {
    setItems([]);
    setPendingConflict(null);
    setMaxReachedWarning(false);
  }, []);

  const confirmConflict = useCallback(() => {
    if (!pendingConflict) return;
    setItems([pendingConflict.incoming]);
    setPendingConflict(null);
    setMaxReachedWarning(false);
  }, [pendingConflict]);

  const dismissConflict = useCallback(() => setPendingConflict(null), []);
  const dismissMaxWarning = useCallback(() => setMaxReachedWarning(false), []);

  const compareHref = useMemo(() => {
    if (items.length === 0) return "/compare";
    return `/compare?slugs=${encodeURIComponent(items.map((i) => i.slug).join(","))}`;
  }, [items]);

  const value = useMemo<CompareContextValue>(
    () => ({
      items,
      isInCompare,
      resolveCompareGroup,
      toggleItem,
      addItem,
      removeItem,
      clearAll,
      pendingConflict,
      confirmConflict,
      dismissConflict,
      maxReachedWarning,
      dismissMaxWarning,
      compareHref,
    }),
    [
      items,
      isInCompare,
      resolveCompareGroup,
      toggleItem,
      addItem,
      removeItem,
      clearAll,
      pendingConflict,
      confirmConflict,
      dismissConflict,
      maxReachedWarning,
      dismissMaxWarning,
      compareHref,
    ]
  );

  return <CompareContext.Provider value={value}>{children}</CompareContext.Provider>;
}

export function useCompare() {
  const ctx = useContext(CompareContext);
  if (!ctx) {
    throw new Error("useCompare must be used inside CompareProvider");
  }
  return ctx;
}
