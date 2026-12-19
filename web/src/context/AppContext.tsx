"use client";

import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { flushSync } from "react-dom";
import { dictionary, Dictionary, Locale } from "@/lib/i18n";
import { buildFallbackMegaMenu } from "@/data/catalog";
import { MegaMenuNode, UserSummary, zyntroApi } from "@/lib/api";

export type ThemeMode = "light" | "dark";
export interface ThemeOrigin {
  x: number;
  y: number;
}

interface ViewTransitionLike {
  ready: Promise<void>;
  finished: Promise<void>;
}

type DocumentWithViewTransition = Document & {
  startViewTransition?: (updateCallback: () => void) => ViewTransitionLike;
};

interface AppContextValue {
  theme: ThemeMode;
  toggleTheme: (origin?: ThemeOrigin) => void;
  locale: Locale;
  toggleLocale: () => void;
  t: Dictionary;
  cartCount: number;
  setCartCount: (count: number) => void;
  addToCart: (title: string) => void;
  showToast: (message: string) => void;
  toastMessage: string | null;
  searchQuery: string;
  setSearchQuery: (q: string) => void;
  megaMenuNodes: MegaMenuNode[];
  user: UserSummary | null;
  authReady: boolean;
  setSession: (user: UserSummary | null) => void;
  clearSession: () => void;
}

const AppContext = createContext<AppContextValue | null>(null);

export function AppProvider({ children }: { children: React.ReactNode }) {
  const [theme, setTheme] = useState<ThemeMode>("light");
  const [locale, setLocale] = useState<Locale>("en");
  const [cartCount, setCartCount] = useState<number>(0);
  const [toastMessage, setToastMessage] = useState<string | null>(null);
  const [searchQuery, setSearchQuery] = useState<string>("");
  const [megaMenuNodes, setMegaMenuNodes] = useState<MegaMenuNode[]>(() => buildFallbackMegaMenu("en"));
  const [user, setUser] = useState<UserSummary | null>(null);
  const [authReady, setAuthReady] = useState<boolean>(false);
  const isTransitioningRef = useRef(false);
  const toastTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    return () => {
      if (toastTimerRef.current !== null) {
        clearTimeout(toastTimerRef.current);
      }
    };
  }, []);

  useEffect(() => {
    const savedTheme = localStorage.getItem("zyntro_theme") as ThemeMode | null;
    const savedLocale = localStorage.getItem("zyntro_locale") as Locale | null;

    if (savedTheme === "dark" || savedTheme === "light") setTheme(savedTheme);
    if (savedLocale === "ar" || savedLocale === "en") setLocale(savedLocale);

    let active = true;
    zyntroApi
      .getProfile()
      .then((res) => {
        if (active && res.data) {
          setUser(res.data);
        }
      })
      .catch(() => {})
      .finally(() => {
        if (active) setAuthReady(true);
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    const root = document.documentElement;
    root.classList.toggle("dark", theme === "dark");
    localStorage.setItem("zyntro_theme", theme);
  }, [theme]);

  useEffect(() => {
    const root = document.documentElement;
    root.dir = locale === "ar" ? "rtl" : "ltr";
    root.lang = locale;
    localStorage.setItem("zyntro_locale", locale);
  }, [locale]);

  useEffect(() => {
    let active = true;
    const fallback = buildFallbackMegaMenu(locale);
    zyntroApi
      .getMegaMenu(locale)
      .then((res) => {
        if (!active) return;
        setMegaMenuNodes(res.data && res.data.length > 0 ? res.data : fallback);
      })
      .catch(() => {
        if (active) setMegaMenuNodes(fallback);
      });
    return () => {
      active = false;
    };
  }, [locale]);

  const toggleTheme = useCallback(
    (origin?: ThemeOrigin) => {
      if (isTransitioningRef.current) return;

      const nextTheme: ThemeMode = theme === "light" ? "dark" : "light";
      const isSuckingToLight = theme === "dark";
      const doc = document as DocumentWithViewTransition;
      const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

      if (typeof doc.startViewTransition !== "function" || reducedMotion) {
        setTheme(nextTheme);
        return;
      }

      isTransitioningRef.current = true;
      const root = document.documentElement;
      const x = origin?.x ?? window.innerWidth - 64;
      const y = origin?.y ?? 56;
      const maxRadius = Math.hypot(
        Math.max(x, window.innerWidth - x),
        Math.max(y, window.innerHeight - y)
      );

      root.classList.remove("theme-sucking", "theme-expanding");
      root.classList.add(isSuckingToLight ? "theme-sucking" : "theme-expanding");

      const transition = doc.startViewTransition(() => {
        flushSync(() => {
          setTheme(nextTheme);
        });
        root.classList.toggle("dark", nextTheme === "dark");
      });

      transition.ready
        .then(() => {
          const pseudo = isSuckingToLight
            ? "::view-transition-old(root)"
            : "::view-transition-new(root)";
          const keyframes = isSuckingToLight
            ? [
                `circle(${maxRadius}px at ${x}px ${y}px)`,
                `circle(0px at ${x}px ${y}px)`,
              ]
            : [
                `circle(0px at ${x}px ${y}px)`,
                `circle(${maxRadius}px at ${x}px ${y}px)`,
              ];

          document.documentElement.animate(
            { clipPath: keyframes },
            {
              duration: 520,
              easing: "cubic-bezier(0.22, 1, 0.36, 1)",
              fill: "forwards",
              pseudoElement: pseudo,
            }
          );
        })
        .catch(() => {});

      transition.finished.finally(() => {
        root.classList.remove("theme-sucking", "theme-expanding");
        isTransitioningRef.current = false;
      });
    },
    [theme]
  );

  const showToast = useCallback((message: string) => {
    setToastMessage(message);
    if (toastTimerRef.current !== null) {
      clearTimeout(toastTimerRef.current);
    }
    toastTimerRef.current = setTimeout(() => {
      setToastMessage(null);
      toastTimerRef.current = null;
    }, 2600);
  }, []);

  const addToCart = useCallback(
    (title: string) => {
      const label = dictionary[locale].addedToast;
      showToast(`${label}: ${title}`);
    },
    [locale, showToast]
  );

  const setSession = useCallback((nextUser: UserSummary | null) => {
    setUser(nextUser);
  }, []);

  const clearSession = useCallback(() => {
    setUser(null);
  }, []);

  const value = useMemo<AppContextValue>(
    () => ({
      theme,
      toggleTheme,
      locale,
      toggleLocale: () => setLocale((prev) => (prev === "en" ? "ar" : "en")),
      t: dictionary[locale],
      cartCount,
      setCartCount,
      addToCart,
      showToast,
      toastMessage,
      searchQuery,
      setSearchQuery,
      megaMenuNodes,
      user,
      authReady,
      setSession,
      clearSession,
    }),
    [theme, toggleTheme, locale, cartCount, addToCart, showToast, toastMessage, searchQuery, megaMenuNodes, user, authReady, setSession, clearSession]
  );

  return <AppContext.Provider value={value}>{children}</AppContext.Provider>;
}

export function useApp() {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error("useApp must be used inside AppProvider");
  return ctx;
}
