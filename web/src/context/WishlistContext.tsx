"use client";

import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { useApp } from "@/context/AppContext";
import { useCart } from "@/context/CartContext";
import { ApiClientError, WishlistItemDto, extractErrorMessage, zyntroApi } from "@/lib/api";

interface WishlistContextValue {
  items: WishlistItemDto[];
  loading: boolean;
  isWishlisted: (productId: string) => boolean;
  toggleWishlist: (productId: string, sku?: string | null, slug?: string | null) => Promise<boolean>;
  moveToCart: (productId: string) => Promise<boolean>;
  refreshWishlist: () => Promise<void>;
}

const WishlistContext = createContext<WishlistContextValue | null>(null);

export function WishlistProvider({ children }: { children: React.ReactNode }) {
  const { user, authReady, locale, showToast } = useApp();
  const { refreshCart } = useCart();
  const [items, setItems] = useState<WishlistItemDto[]>([]);
  const [loading, setLoading] = useState(false);

  const refreshWishlist = useCallback(async () => {
    if (!user) {
      setItems([]);
      return;
    }
    setLoading(true);
    try {
      const res = await zyntroApi.listWishlist(locale);
      setItems(res.data ?? []);
    } catch {
      // Keep current list on transient error.
    } finally {
      setLoading(false);
    }
  }, [user, locale]);

  useEffect(() => {
    if (!authReady) return;
    void refreshWishlist();
  }, [authReady, user?.id, locale, refreshWishlist]);

  const idSet = useMemo(() => new Set(items.map((i) => i.productId)), [items]);

  const isWishlisted = useCallback((productId: string) => idSet.has(productId), [idSet]);

  const toggleWishlist = useCallback(
    async (productId: string, sku?: string | null, slug?: string | null) => {
      if (!user) {
        showToast(locale === "ar" ? "يرجى تسجيل الدخول لحفظ المنتجات في المفضلة." : "Sign in to save items to your wishlist.");
        return false;
      }
      try {
        if (idSet.has(productId)) {
          await zyntroApi.removeWishlistItem(productId);
          setItems((prev) => prev.filter((i) => i.productId !== productId));
          return false;
        }
        try {
          const res = await zyntroApi.addWishlistItem(productId, sku, locale);
          if (res.data) {
            setItems((prev) => [res.data!, ...prev.filter((i) => i.productId !== res.data!.productId)]);
            showToast(locale === "ar" ? "تم الحفظ في المفضلة" : "Saved to wishlist");
            return true;
          }
          return false;
        } catch (innerErr) {
          if (innerErr instanceof ApiClientError && innerErr.errorCode === "PRODUCT_NOT_FOUND" && slug) {
            const detailRes = await zyntroApi.getProductDetail(slug, locale);
            const resolvedId = detailRes.data?.id;
            if (!resolvedId) throw innerErr;
            if (idSet.has(resolvedId)) {
              await zyntroApi.removeWishlistItem(resolvedId);
              setItems((prev) => prev.filter((i) => i.productId !== resolvedId));
              return false;
            }
            const retryRes = await zyntroApi.addWishlistItem(resolvedId, sku, locale);
            if (retryRes.data) {
              setItems((prev) => [retryRes.data!, ...prev.filter((i) => i.productId !== retryRes.data!.productId)]);
              showToast(locale === "ar" ? "تم الحفظ في المفضلة" : "Saved to wishlist");
              return true;
            }
            return false;
          }
          throw innerErr;
        }
      } catch (err) {
        showToast(extractErrorMessage(err, "Unable to update wishlist."));
        return idSet.has(productId);
      }
    },
    [user, idSet, locale, showToast]
  );

  const moveToCart = useCallback(
    async (productId: string) => {
      if (!user) return false;
      try {
        await zyntroApi.moveWishlistToCart(productId, locale);
        setItems((prev) => prev.filter((i) => i.productId !== productId));
        await refreshCart();
        showToast(locale === "ar" ? "تم نقل المنتج إلى السلة" : "Moved to cart");
        return true;
      } catch (err) {
        showToast(extractErrorMessage(err, "Unable to move item to cart."));
        return false;
      }
    },
    [user, locale, refreshCart, showToast]
  );

  const value = useMemo<WishlistContextValue>(
    () => ({ items, loading, isWishlisted, toggleWishlist, moveToCart, refreshWishlist }),
    [items, loading, isWishlisted, toggleWishlist, moveToCart, refreshWishlist]
  );

  return <WishlistContext.Provider value={value}>{children}</WishlistContext.Provider>;
}

export function useWishlist() {
  const ctx = useContext(WishlistContext);
  if (!ctx) throw new Error("useWishlist must be used inside WishlistProvider");
  return ctx;
}
