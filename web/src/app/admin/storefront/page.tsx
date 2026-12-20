"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { FlashDealItem, HeroBannerItem } from "@/lib/api";
import { adminApi } from "@/lib/adminApi";
import { extractErrorMessage } from "@/components/admin/adminStyles";
import { StorefrontBannersPanel } from "@/components/admin/StorefrontBannersPanel";
import { StorefrontDealsPanel } from "@/components/admin/StorefrontDealsPanel";

type StorefrontTab = "banners" | "deals";

export default function AdminStorefrontPage() {
  const { locale, t } = useApp();
  const [tab, setTab] = useState<StorefrontTab>("banners");
  const [banners, setBanners] = useState<HeroBannerItem[]>([]);
  const [deals, setDeals] = useState<FlashDealItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const abortRef = useRef<AbortController | null>(null);
  const seqRef = useRef(0);

  const loadStorefront = useCallback(async () => {
    const seq = ++seqRef.current;
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    try {
      const [bRes, dRes] = await Promise.all([
        adminApi.listBanners(locale, { signal: controller.signal }),
        adminApi.listDeals(locale, { signal: controller.signal }),
      ]);
      if (controller.signal.aborted || seq !== seqRef.current) return;
      setBanners(bRes.data ?? []);
      setDeals(dRes.data ?? []);
    } catch (err) {
      if (err instanceof DOMException && err.name === "AbortError") return;
      if (seq !== seqRef.current) return;
      setErrorMsg(extractErrorMessage(err, t.adminLoadFailedError));
    } finally {
      if (!controller.signal.aborted && seq === seqRef.current) {
        setLoading(false);
      }
    }
  }, [locale, t.adminLoadFailedError]);

  useEffect(() => {
    void loadStorefront();
    return () => abortRef.current?.abort();
  }, [loadStorefront]);

  const handleFeedback = useCallback((msg: string | null, err: string | null) => {
    setStatusMsg(msg);
    setErrorMsg(err);
  }, []);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminStorefrontTitle}</h1>
          <p className="text-xs text-[var(--text-secondary)] mt-0.5">{t.adminStorefrontSubtitle}</p>
        </div>
        <div className="flex items-center gap-2">
          <div className="inline-flex rounded-[12px] bg-[var(--bg-surface)] p-1 gap-1">
            {(
              [
                ["banners", t.adminBannersTab],
                ["deals", t.adminDealsTab],
              ] as const
            ).map(([key, label]) => (
              <button
                key={key}
                type="button"
                onClick={() => setTab(key)}
                className={`rounded-[8px] px-3 py-1.5 text-xs font-medium cursor-pointer transition-colors ${
                  tab === key
                    ? "bg-[var(--accent)] text-[var(--accent-ink)]"
                    : "text-[var(--text-secondary)] hover:bg-[var(--bg-raised)]"
                }`}
              >
                {label}
              </button>
            ))}
          </div>
          <Button size="sm" variant="secondary" disabled={loading} onClick={() => void loadStorefront()}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
            <span>{t.adminRefreshBtn}</span>
          </Button>
        </div>
      </div>

      {statusMsg && <p className="text-xs font-medium text-[var(--positive)]">{statusMsg}</p>}
      {errorMsg && <p className="text-xs font-medium text-[var(--negative)]">{errorMsg}</p>}

      {loading && banners.length === 0 && deals.length === 0 ? (
        <div className="rounded-[16px] bg-[var(--bg-surface)] py-10 text-center text-xs text-[var(--text-muted)]">
          {t.adminLoadingText}
        </div>
      ) : tab === "banners" ? (
        <StorefrontBannersPanel
          banners={banners}
          onChanged={loadStorefront}
          onFeedback={handleFeedback}
        />
      ) : (
        <StorefrontDealsPanel
          deals={deals}
          onChanged={loadStorefront}
          onFeedback={handleFeedback}
        />
      )}
    </div>
  );
}
