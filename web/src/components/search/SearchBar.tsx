"use client";

import React, { useCallback, useEffect, useId, useMemo, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { ArrowUpRight, Clock, FolderTree, Search, Tag, X } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { categorySlugToIllustrationKind } from "@/data/catalog";
import { SearchSuggestResponse, zyntroApi } from "@/lib/api";
import { formatNumber, formatPrice, sanitizeImageSrc } from "@/lib/format";
import { TechIllustration } from "@/components/ui/TechIllustration";

const RECENT_SEARCHES_KEY = "zyntro_recent_searches";
const RECENT_UPDATED_EVENT = "zyntro:recent-searches-updated";
const MAX_RECENT_SEARCHES = 6;

function readRecentSearches(): string[] {
  if (typeof window === "undefined") return [];
  try {
    const raw = localStorage.getItem(RECENT_SEARCHES_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    if (!Array.isArray(parsed)) return [];
    return parsed
      .filter((item): item is string => typeof item === "string" && item.trim().length > 0)
      .slice(0, MAX_RECENT_SEARCHES);
  } catch {
    return [];
  }
}

function writeRecentSearches(items: string[]) {
  if (typeof window === "undefined") return;
  try {
    localStorage.setItem(RECENT_SEARCHES_KEY, JSON.stringify(items.slice(0, MAX_RECENT_SEARCHES)));
    window.dispatchEvent(new Event(RECENT_UPDATED_EVENT));
  } catch {
    // Ignore storage quota or private-browsing errors
  }
}

function saveRecentSearch(query: string): string[] {
  const clean = query.trim().slice(0, 100);
  if (!clean) return readRecentSearches();
  const existing = readRecentSearches();
  const lower = clean.toLowerCase();
  const next = [clean, ...existing.filter((item) => item.toLowerCase() !== lower)].slice(
    0,
    MAX_RECENT_SEARCHES
  );
  writeRecentSearches(next);
  return next;
}

interface SearchBarProps {
  className?: string;
  onNavigate?: () => void;
}

interface NavigableItem {
  key: string;
  onSelect: () => void;
}

export function SearchBar({ className = "", onNavigate }: SearchBarProps) {
  const router = useRouter();
  const { locale, t, searchQuery, setSearchQuery } = useApp();
  const listboxId = useId();
  const containerRef = useRef<HTMLDivElement | null>(null);
  const inputRef = useRef<HTMLInputElement | null>(null);
  const optionRefs = useRef<Map<number, HTMLElement>>(new Map());
  const requestSeqRef = useRef(0);
  const abortControllerRef = useRef<AbortController | null>(null);

  const [inputValue, setInputValue] = useState(searchQuery);
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(false);
  const [suggestions, setSuggestions] = useState<SearchSuggestResponse | null>(null);
  const [recentSearches, setRecentSearches] = useState<string[]>([]);
  const [activeIndex, setActiveIndex] = useState<number>(-1);
  const [brokenImages, setBrokenImages] = useState<Record<string, boolean>>({});

  useEffect(() => {
    setInputValue(searchQuery);
  }, [searchQuery]);

  useEffect(() => {
    setRecentSearches(readRecentSearches());
    const onSync = () => setRecentSearches(readRecentSearches());
    window.addEventListener(RECENT_UPDATED_EVENT, onSync);
    return () => window.removeEventListener(RECENT_UPDATED_EVENT, onSync);
  }, []);

  useEffect(() => {
    const handlePointerDown = (event: PointerEvent) => {
      if (!containerRef.current?.contains(event.target as Node)) {
        setOpen(false);
        setActiveIndex(-1);
      }
    };
    document.addEventListener("pointerdown", handlePointerDown);
    return () => document.removeEventListener("pointerdown", handlePointerDown);
  }, []);

  const trimmedQuery = inputValue.trim().slice(0, 100);

  useEffect(() => {
    if (!open || !trimmedQuery) {
      abortControllerRef.current?.abort();
      abortControllerRef.current = null;
      if (!trimmedQuery) {
        setSuggestions(null);
      }
      setLoading(false);
      return;
    }

    const reqSeq = ++requestSeqRef.current;
    const timer = setTimeout(() => {
      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;
      setLoading(true);

      zyntroApi
        .searchSuggest(
          { q: trimmedQuery, locale, limit: 6 },
          { signal: controller.signal }
        )
        .then((res) => {
          if (controller.signal.aborted || reqSeq !== requestSeqRef.current) return;
          setSuggestions(res.data ?? null);
          setBrokenImages({});
        })
        .catch((err: unknown) => {
          if (err instanceof DOMException && err.name === "AbortError") return;
          if (reqSeq !== requestSeqRef.current) return;
          setSuggestions(null);
        })
        .finally(() => {
          if (!controller.signal.aborted && reqSeq === requestSeqRef.current) {
            setLoading(false);
          }
        });
    }, 200);

    return () => {
      clearTimeout(timer);
      abortControllerRef.current?.abort();
    };
  }, [trimmedQuery, locale, open]);

  useEffect(() => {
    return () => {
      abortControllerRef.current?.abort();
    };
  }, []);

  const navigateAndClose = useCallback(
    (href: string) => {
      setOpen(false);
      setActiveIndex(-1);
      onNavigate?.();
      router.push(href);
    },
    [onNavigate, router]
  );

  const submitSearch = useCallback(
    (rawQuery: string) => {
      const clean = rawQuery.trim().slice(0, 100);
      if (clean) {
        setRecentSearches(saveRecentSearch(clean));
      }
      setSearchQuery(clean);
      setInputValue(clean);
      navigateAndClose(clean ? `/search?q=${encodeURIComponent(clean)}` : "/search");
    },
    [navigateAndClose, setSearchQuery]
  );

  const clearRecent = useCallback(() => {
    writeRecentSearches([]);
    setRecentSearches([]);
    setActiveIndex(-1);
  }, []);

  const showRecentMode = open && trimmedQuery.length === 0 && recentSearches.length > 0;
  const showSuggestMode = open && trimmedQuery.length > 0;
  const dropdownVisible = showRecentMode || showSuggestMode;

  const navigableItems = useMemo<NavigableItem[]>(() => {
    if (!dropdownVisible) return [];
    if (showRecentMode) {
      return recentSearches.map((q) => ({
        key: `recent-${q}`,
        onSelect: () => submitSearch(q),
      }));
    }

    const items: NavigableItem[] = [];
    if (suggestions) {
      for (const cat of suggestions.categories) {
        items.push({
          key: `cat-${cat.slug}`,
          onSelect: () => navigateAndClose(`/categories?dept=${encodeURIComponent(cat.slug)}`),
        });
      }
      for (const brand of suggestions.brands) {
        items.push({
          key: `brand-${brand.slug}`,
          onSelect: () => navigateAndClose(`/search?brand=${encodeURIComponent(brand.slug)}`),
        });
      }
      for (const prod of suggestions.products) {
        items.push({
          key: `prod-${prod.id}`,
          onSelect: () => {
            if (trimmedQuery) {
              setRecentSearches(saveRecentSearch(trimmedQuery));
            }
            navigateAndClose(`/products/${encodeURIComponent(prod.slug)}`);
          },
        });
      }
    }

    items.push({
      key: "submit-all",
      onSelect: () => submitSearch(trimmedQuery),
    });

    return items;
  }, [
    dropdownVisible,
    showRecentMode,
    recentSearches,
    suggestions,
    trimmedQuery,
    submitSearch,
    navigateAndClose,
  ]);

  useEffect(() => {
    setActiveIndex((prev) => {
      if (navigableItems.length === 0) return -1;
      return prev >= navigableItems.length ? navigableItems.length - 1 : prev;
    });
  }, [navigableItems.length]);

  useEffect(() => {
    if (activeIndex >= 0) {
      optionRefs.current.get(activeIndex)?.scrollIntoView({ block: "nearest" });
    }
  }, [activeIndex]);

  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === "ArrowDown") {
      e.preventDefault();
      if (!open) {
        setOpen(true);
        setActiveIndex(0);
        return;
      }
      if (navigableItems.length > 0) {
        setActiveIndex((prev) => (prev + 1) % navigableItems.length);
      }
    } else if (e.key === "ArrowUp") {
      e.preventDefault();
      if (!open) {
        setOpen(true);
        if (navigableItems.length > 0) {
          setActiveIndex(navigableItems.length - 1);
        }
        return;
      }
      if (navigableItems.length > 0) {
        setActiveIndex((prev) => (prev <= 0 ? navigableItems.length - 1 : prev - 1));
      }
    } else if (e.key === "Escape") {
      if (open) {
        e.preventDefault();
        setOpen(false);
        setActiveIndex(-1);
      }
    } else if (e.key === "Enter") {
      if (open && activeIndex >= 0 && navigableItems[activeIndex]) {
        e.preventDefault();
        navigableItems[activeIndex].onSelect();
      }
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    submitSearch(inputValue);
  };

  const activeOptionId =
    dropdownVisible && activeIndex >= 0 && navigableItems[activeIndex]
      ? `${listboxId}-opt-${activeIndex}`
      : undefined;

  let optionCursor = 0;

  return (
    <div ref={containerRef} className={`relative ${className}`}>
      <form onSubmit={handleSubmit} role="search" className="relative flex items-center">
        <Search
          className="pointer-events-none absolute start-4 top-1/2 -translate-y-1/2 h-5 w-5 text-[var(--text-secondary)]"
          strokeWidth={1.75}
        />
        <input
          ref={inputRef}
          type="text"
          role="combobox"
          aria-autocomplete="list"
          aria-expanded={dropdownVisible}
          aria-controls={listboxId}
          aria-activedescendant={activeOptionId}
          aria-label={t.searchPlaceholder}
          value={inputValue}
          onFocus={() => setOpen(true)}
          onChange={(e) => {
            const val = e.target.value;
            setInputValue(val);
            setOpen(true);
            setActiveIndex(-1);
          }}
          onKeyDown={handleKeyDown}
          placeholder={t.searchInputPlaceholder}
          maxLength={100}
          className="h-[44px] w-full rounded-full border border-[var(--border-hairline)] bg-[var(--bg-surface)] ps-11 pe-14 text-sm font-normal text-[var(--text-primary)] placeholder:text-[var(--text-muted)] caret-[#ff531c] shadow-[var(--shadow-sm)] focus:border-[1.5px] focus:border-[var(--text-primary)] focus:outline-none transition-colors"
        />

        <div className="absolute end-2.5 top-1/2 -translate-y-1/2 flex items-center gap-0.5">
          {inputValue.length > 0 && (
            <button
              type="button"
              onClick={() => {
                setInputValue("");
                setSuggestions(null);
                setActiveIndex(-1);
                setOpen(true);
                inputRef.current?.focus();
              }}
              aria-label={t.clearSearchLabel}
              className="flex h-6 w-6 items-center justify-center rounded-full text-[var(--text-muted)] hover:bg-[var(--bg-surface)] hover:text-[var(--text-primary)] cursor-pointer transition-colors"
            >
              <X className="h-3.5 w-3.5" strokeWidth={1.5} />
            </button>
          )}
          <button
            type="submit"
            aria-label={t.submitSearchLabel}
            className="flex h-6 w-6 items-center justify-center rounded-full text-[var(--text-secondary)] hover:bg-[var(--bg-surface)] hover:text-[var(--accent)] cursor-pointer transition-colors"
          >
            <ArrowUpRight
              className={`h-3.5 w-3.5 ${locale === "ar" ? "-scale-x-100" : ""}`}
              strokeWidth={1.5}
            />
          </button>
        </div>
      </form>

      {dropdownVisible && (
        <div
          id={listboxId}
          role="listbox"
          className="absolute start-0 end-0 top-full z-50 mt-2 max-h-[75vh] overflow-y-auto rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] shadow-[var(--shadow-md)]"
        >
          {showRecentMode && (
            <div className="p-2">
              <div className="flex items-center justify-between px-2.5 py-1.5">
                <span className="text-[11px] font-medium text-[var(--text-muted)]">
                  {t.recentSearches}
                </span>
                <button
                  type="button"
                  onClick={clearRecent}
                  className="text-[11px] font-medium text-[var(--accent)] hover:underline cursor-pointer"
                >
                  {t.clearRecentSearches}
                </button>
              </div>
              <ul className="space-y-0.5">
                {recentSearches.map((recent) => {
                  const idx = optionCursor++;
                  const isActive = idx === activeIndex;
                  return (
                    <li key={recent}>
                      <button
                        ref={(el) => {
                          if (el) optionRefs.current.set(idx, el);
                          else optionRefs.current.delete(idx);
                        }}
                        id={`${listboxId}-opt-${idx}`}
                        type="button"
                        role="option"
                        aria-selected={isActive}
                        onMouseEnter={() => setActiveIndex(idx)}
                        onClick={() => submitSearch(recent)}
                        className={`flex w-full items-center gap-2.5 rounded-[8px] px-2.5 py-2 text-start text-sm cursor-pointer transition-colors ${
                          isActive
                            ? "bg-[var(--bg-raised)] text-[var(--text-primary)]"
                            : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
                        }`}
                      >
                        <Clock className="h-3.5 w-3.5 shrink-0 text-[var(--text-muted)]" strokeWidth={1.5} />
                        <span className="truncate">{recent}</span>
                      </button>
                    </li>
                  );
                })}
              </ul>
            </div>
          )}

          {showSuggestMode && (
            <div className="divide-y divide-[var(--border-hairline)]">
              {loading && !suggestions && (
                <div className="p-3 space-y-2">
                  <div className="h-3.5 w-28 rounded bg-[var(--bg-raised)] animate-pulse" />
                  <div className="h-10 w-full rounded-[8px] bg-[var(--bg-raised)] animate-pulse" />
                  <div className="h-10 w-full rounded-[8px] bg-[var(--bg-raised)] animate-pulse" />
                </div>
              )}

              {suggestions && suggestions.categories.length > 0 && (
                <div className="p-2">
                  <div className="px-2.5 py-1 text-[11px] font-medium text-[var(--text-muted)]">
                    {t.suggestedCategories}
                  </div>
                  <div className="space-y-0.5">
                    {suggestions.categories.map((cat) => {
                      const idx = optionCursor++;
                      const isActive = idx === activeIndex;
                      return (
                        <button
                          key={cat.slug}
                          ref={(el) => {
                            if (el) optionRefs.current.set(idx, el);
                            else optionRefs.current.delete(idx);
                          }}
                          id={`${listboxId}-opt-${idx}`}
                          type="button"
                          role="option"
                          aria-selected={isActive}
                          onMouseEnter={() => setActiveIndex(idx)}
                          onClick={() =>
                            navigateAndClose(`/categories?dept=${encodeURIComponent(cat.slug)}`)
                          }
                          className={`flex w-full items-center justify-between gap-2 rounded-[8px] px-2.5 py-1.5 text-start text-xs cursor-pointer transition-colors ${
                            isActive
                              ? "bg-[var(--bg-raised)] text-[var(--text-primary)]"
                              : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
                          }`}
                        >
                          <span className="flex min-w-0 items-center gap-2">
                            <FolderTree
                              className="h-3.5 w-3.5 shrink-0 text-[var(--accent)]"
                              strokeWidth={1.5}
                            />
                            <span className="truncate font-medium text-[var(--text-primary)]">
                              {cat.name}
                            </span>
                          </span>
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}

              {suggestions && suggestions.brands.length > 0 && (
                <div className="p-2">
                  <div className="px-2.5 py-1 text-[11px] font-medium text-[var(--text-muted)]">
                    {t.suggestedBrands}
                  </div>
                  <div className="space-y-0.5">
                    {suggestions.brands.map((brand) => {
                      const idx = optionCursor++;
                      const isActive = idx === activeIndex;
                      return (
                        <button
                          key={brand.slug}
                          ref={(el) => {
                            if (el) optionRefs.current.set(idx, el);
                            else optionRefs.current.delete(idx);
                          }}
                          id={`${listboxId}-opt-${idx}`}
                          type="button"
                          role="option"
                          aria-selected={isActive}
                          onMouseEnter={() => setActiveIndex(idx)}
                          onClick={() =>
                            navigateAndClose(`/search?brand=${encodeURIComponent(brand.slug)}`)
                          }
                          className={`flex w-full items-center justify-between gap-2 rounded-[8px] px-2.5 py-1.5 text-start text-xs cursor-pointer transition-colors ${
                            isActive
                              ? "bg-[var(--bg-raised)] text-[var(--text-primary)]"
                              : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)] hover:text-[var(--text-primary)]"
                          }`}
                        >
                          <span className="flex min-w-0 items-center gap-2">
                            <Tag className="h-3.5 w-3.5 shrink-0 text-[var(--text-muted)]" strokeWidth={1.5} />
                            <span className="truncate font-medium text-[var(--text-primary)]">
                              {brand.name}
                            </span>
                          </span>
                          <span className="font-mono-tabular shrink-0 text-[11px] text-[var(--text-muted)]">
                            {formatNumber(brand.productCount)} {t.itemsLabel}
                          </span>
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}

              {suggestions && suggestions.products.length > 0 && (
                <div className="p-2">
                  <div className="px-2.5 py-1 text-[11px] font-medium text-[var(--text-muted)]">
                    {t.suggestedProducts}
                  </div>
                  <div className="space-y-0.5">
                    {suggestions.products.map((prod) => {
                      const idx = optionCursor++;
                      const isActive = idx === activeIndex;
                      const safeImg = sanitizeImageSrc(prod.primaryImageUrl, "");
                      const showImg = Boolean(safeImg) && !brokenImages[prod.id];
                      return (
                        <button
                          key={prod.id}
                          ref={(el) => {
                            if (el) optionRefs.current.set(idx, el);
                            else optionRefs.current.delete(idx);
                          }}
                          id={`${listboxId}-opt-${idx}`}
                          type="button"
                          role="option"
                          aria-selected={isActive}
                          onMouseEnter={() => setActiveIndex(idx)}
                          onClick={() => {
                            if (trimmedQuery) {
                              setRecentSearches(saveRecentSearch(trimmedQuery));
                            }
                            navigateAndClose(`/products/${encodeURIComponent(prod.slug)}`);
                          }}
                          className={`flex w-full items-center gap-3 rounded-[8px] px-2.5 py-2 text-start cursor-pointer transition-colors ${
                            isActive
                              ? "bg-[var(--bg-raised)]"
                              : "hover:bg-[var(--bg-raised)]"
                          }`}
                        >
                          <div className="flex h-10 w-10 shrink-0 items-center justify-center overflow-hidden rounded-[8px] bg-[var(--bg-raised)] p-1">
                            {showImg ? (
                              <img
                                src={safeImg}
                                alt={prod.name}
                                onError={() =>
                                  setBrokenImages((prev) => ({ ...prev, [prod.id]: true }))
                                }
                                className="h-full w-full object-contain"
                              />
                            ) : (
                              <TechIllustration
                                kind={categorySlugToIllustrationKind(prod.categoryName)}
                                className="h-8 w-8"
                              />
                            )}
                          </div>
                          <div className="min-w-0 flex-1">
                            <div className="truncate text-xs font-medium text-[var(--text-primary)]">
                              {prod.name}
                            </div>
                            <div className="mt-0.5 flex items-center gap-1.5 text-[11px] text-[var(--text-muted)] truncate">
                              <span>{prod.brandName}</span>
                              <span>·</span>
                              <span className="truncate">{prod.categoryName}</span>
                              {!prod.inStock && (
                                <>
                                  <span>·</span>
                                  <span className="text-[var(--negative)]">{t.outOfStock}</span>
                                </>
                              )}
                            </div>
                          </div>
                          <div className="shrink-0 text-end">
                            <div
                              className="font-mono-tabular text-xs font-medium text-[var(--text-primary)]"
                              dir="ltr"
                            >
                              {formatPrice(prod.minPrice)} {t.currency}
                            </div>
                            {prod.discountPercent && prod.discountPercent > 0 ? (
                              <div
                                className="font-mono-tabular text-[10px] font-semibold text-[var(--accent)]"
                                dir="ltr"
                              >
                                -{prod.discountPercent}%
                              </div>
                            ) : null}
                          </div>
                        </button>
                      );
                    })}
                  </div>
                </div>
              )}

              {!loading &&
                suggestions &&
                suggestions.products.length === 0 &&
                suggestions.categories.length === 0 &&
                suggestions.brands.length === 0 && (
                  <div className="px-4 py-3 text-xs text-[var(--text-muted)]">
                    {t.noSuggestions}
                  </div>
                )}

              <div className="p-2">
                {(() => {
                  const idx = optionCursor++;
                  const isActive = idx === activeIndex;
                  return (
                    <button
                      ref={(el) => {
                        if (el) optionRefs.current.set(idx, el);
                        else optionRefs.current.delete(idx);
                      }}
                      id={`${listboxId}-opt-${idx}`}
                      type="button"
                      role="option"
                      aria-selected={isActive}
                      onMouseEnter={() => setActiveIndex(idx)}
                      onClick={() => submitSearch(trimmedQuery)}
                      className={`flex w-full items-center justify-between gap-2 rounded-[8px] px-2.5 py-2 text-start text-xs font-medium cursor-pointer transition-colors ${
                        isActive
                          ? "bg-[var(--accent-soft)] text-[var(--accent)]"
                          : "text-[var(--accent)] hover:bg-[var(--accent-soft)]"
                      }`}
                    >
                      <span className="flex min-w-0 items-center gap-2">
                        <Search className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} />
                        <span className="truncate">
                          {t.searchForQuery} &ldquo;{trimmedQuery}&rdquo;
                        </span>
                      </span>
                      <ArrowUpRight
                        className={`h-3.5 w-3.5 shrink-0 ${locale === "ar" ? "-scale-x-100" : ""}`}
                        strokeWidth={1.5}
                      />
                    </button>
                  );
                })()}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
