"use client";

import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { useApp } from "@/context/AppContext";
import { useDelivery } from "@/context/DeliveryContext";
import { CartPayload, FulfillmentType, extractErrorMessage, zyntroApi } from "@/lib/api";

const CART_SYNC_KEY = "zyntro_cart_sync_v1";

interface CartContextValue {
  cart: CartPayload | null;
  loading: boolean;
  mutating: boolean;
  error: string | null;
  refreshCart: (opts?: { fulfillmentType?: FulfillmentType; pickupBranchId?: string | null; zoneId?: string | null }) => Promise<CartPayload | null>;
  addSkuToCart: (sku: string, quantity: number, labelForToast?: string) => Promise<boolean>;
  addProductToCartBySlug: (slug: string, labelForToast: string) => Promise<boolean>;
  updateQuantity: (sku: string, quantity: number) => Promise<boolean>;
  removeItem: (sku: string) => Promise<boolean>;
  clearCart: () => Promise<void>;
  applyCoupon: (code: string) => Promise<{ ok: boolean; error?: string }>;
  removeCoupon: () => Promise<boolean>;
  clearError: () => void;
}

const CartContext = createContext<CartContextValue | null>(null);

export function CartProvider({ children }: { children: React.ReactNode }) {
  const { locale, user, authReady, setCartCount, showToast } = useApp();
  const { selectedZone } = useDelivery();
  const [cart, setCart] = useState<CartPayload | null>(null);
  const [loading, setLoading] = useState(false);
  const [mutating, setMutating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const prevUserIdRef = useRef<string | null>(null);
  const reqSeqRef = useRef(0);

  const notifyOtherTabs = useCallback(() => {
    try {
      localStorage.setItem(CART_SYNC_KEY, String(Date.now()));
    } catch {
      // Ignore storage errors in restricted contexts.
    }
  }, []);

  const applyCartState = useCallback(
    (next: CartPayload | null) => {
      setCart(next);
      setCartCount(next?.totalQuantity ?? 0);
    },
    [setCartCount]
  );

  const refreshCart = useCallback(
    async (opts?: { fulfillmentType?: FulfillmentType; pickupBranchId?: string | null; zoneId?: string | null }) => {
      const seq = ++reqSeqRef.current;
      setLoading(true);
      try {
        const res = await zyntroApi.getCart({
          locale,
          zoneId: opts?.zoneId !== undefined ? opts.zoneId : (selectedZone?.id ?? null),
          fulfillmentType: opts?.fulfillmentType ?? "HOME_DELIVERY",
          pickupBranchId: opts?.pickupBranchId ?? null,
        });
        if (seq === reqSeqRef.current && res.data) {
          applyCartState(res.data);
          setError(null);
          return res.data;
        }
        return null;
      } catch (err) {
        if (seq === reqSeqRef.current) {
          setError(extractErrorMessage(err, "Unable to load cart."));
        }
        return null;
      } finally {
        if (seq === reqSeqRef.current) {
          setLoading(false);
        }
      }
    },
    [locale, selectedZone?.id, applyCartState]
  );

  useEffect(() => {
    if (!authReady) return;
    const currentUserId = user?.id ?? null;
    const justLoggedIn = prevUserIdRef.current === null && currentUserId !== null;
    prevUserIdRef.current = currentUserId;

    if (justLoggedIn) {
      zyntroApi
        .mergeGuestCart(locale)
        .then((res) => {
          if (res.data) {
            applyCartState(res.data);
            notifyOtherTabs();
          }
        })
        .catch(() => {
          void refreshCart();
        });
    } else {
      void refreshCart();
    }
  }, [authReady, user?.id, locale, selectedZone?.id, refreshCart, applyCartState, notifyOtherTabs]);

  useEffect(() => {
    const onStorage = (e: StorageEvent) => {
      if (e.key === CART_SYNC_KEY) {
        void refreshCart();
      }
    };
    window.addEventListener("storage", onStorage);
    return () => window.removeEventListener("storage", onStorage);
  }, [refreshCart]);

  const addSkuToCart = useCallback(
    async (sku: string, quantity: number, labelForToast?: string) => {
      ++reqSeqRef.current;
      setMutating(true);
      setError(null);
      try {
        const res = await zyntroApi.addCartItem(sku, quantity, locale, selectedZone?.id ?? null);
        if (res.data) {
          applyCartState(res.data);
          notifyOtherTabs();
          if (labelForToast) {
            showToast(labelForToast);
          }
          return true;
        }
        return false;
      } catch (err) {
        const msg = extractErrorMessage(err, "Unable to add item to cart.");
        setError(msg);
        showToast(msg);
        return false;
      } finally {
        setMutating(false);
      }
    },
    [locale, selectedZone?.id, applyCartState, notifyOtherTabs, showToast]
  );

  const addProductToCartBySlug = useCallback(
    async (slug: string, labelForToast: string) => {
      setMutating(true);
      setError(null);
      try {
        const detailRes = await zyntroApi.getProductDetail(slug, locale);
        const variants = detailRes.data?.variants ?? [];
        const chosen =
          variants.find((v) => v.defaultVariant && v.inStock) ??
          variants.find((v) => v.inStock) ??
          variants[0];
        if (!chosen || !chosen.inStock) {
          const msg = locale === "ar" ? "المنتج غير متوفر حالياً." : "This product is currently out of stock.";
          setError(msg);
          showToast(msg);
          return false;
        }
        return await addSkuToCart(chosen.sku, 1, labelForToast);
      } catch (err) {
        const msg = extractErrorMessage(err, "Unable to add item to cart.");
        setError(msg);
        showToast(msg);
        return false;
      } finally {
        setMutating(false);
      }
    },
    [locale, addSkuToCart, showToast]
  );

  const updateQuantity = useCallback(
    async (sku: string, quantity: number) => {
      ++reqSeqRef.current;
      setMutating(true);
      setError(null);
      try {
        const res = await zyntroApi.updateCartItem(sku, quantity, locale, selectedZone?.id ?? null);
        if (res.data) {
          applyCartState(res.data);
          notifyOtherTabs();
          return true;
        }
        return false;
      } catch (err) {
        const msg = extractErrorMessage(err, "Unable to update quantity.");
        setError(msg);
        return false;
      } finally {
        setMutating(false);
      }
    },
    [locale, selectedZone?.id, applyCartState, notifyOtherTabs]
  );

  const removeItem = useCallback(
    async (sku: string) => {
      ++reqSeqRef.current;
      setMutating(true);
      setError(null);
      try {
        const res = await zyntroApi.removeCartItem(sku, locale, selectedZone?.id ?? null);
        if (res.data) {
          applyCartState(res.data);
          notifyOtherTabs();
          return true;
        }
        return false;
      } catch (err) {
        setError(extractErrorMessage(err, "Unable to remove item."));
        return false;
      } finally {
        setMutating(false);
      }
    },
    [locale, selectedZone?.id, applyCartState, notifyOtherTabs]
  );

  const clearCart = useCallback(async () => {
    ++reqSeqRef.current;
    setMutating(true);
    try {
      const res = await zyntroApi.clearCart(locale);
      if (res.data) {
        applyCartState(res.data);
        notifyOtherTabs();
      }
    } catch {
      // Ignore clear error
    } finally {
      setMutating(false);
    }
  }, [locale, applyCartState, notifyOtherTabs]);

  const applyCoupon = useCallback(
    async (code: string) => {
      ++reqSeqRef.current;
      setMutating(true);
      setError(null);
      try {
        const res = await zyntroApi.applyCartCoupon(code, locale, selectedZone?.id ?? null);
        if (res.data) {
          applyCartState(res.data);
          notifyOtherTabs();
          return { ok: true };
        }
        return { ok: false, error: "Unable to apply promo code." };
      } catch (err) {
        const msg = extractErrorMessage(err, "Invalid promo code.");
        return { ok: false, error: msg };
      } finally {
        setMutating(false);
      }
    },
    [locale, selectedZone?.id, applyCartState, notifyOtherTabs]
  );

  const removeCoupon = useCallback(async () => {
    ++reqSeqRef.current;
    setMutating(true);
    try {
      const res = await zyntroApi.removeCartCoupon(locale, selectedZone?.id ?? null);
      if (res.data) {
        applyCartState(res.data);
        notifyOtherTabs();
        return true;
      }
      return false;
    } catch {
      return false;
    } finally {
      setMutating(false);
    }
  }, [locale, selectedZone?.id, applyCartState, notifyOtherTabs]);

  const value = useMemo<CartContextValue>(
    () => ({
      cart,
      loading,
      mutating,
      error,
      refreshCart,
      addSkuToCart,
      addProductToCartBySlug,
      updateQuantity,
      removeItem,
      clearCart,
      applyCoupon,
      removeCoupon,
      clearError: () => setError(null),
    }),
    [
      cart,
      loading,
      mutating,
      error,
      refreshCart,
      addSkuToCart,
      addProductToCartBySlug,
      updateQuantity,
      removeItem,
      clearCart,
      applyCoupon,
      removeCoupon,
    ]
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart() {
  const ctx = useContext(CartContext);
  if (!ctx) throw new Error("useCart must be used inside CartProvider");
  return ctx;
}
