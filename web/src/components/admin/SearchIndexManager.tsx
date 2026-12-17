"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import {
  Activity,
  CheckCircle2,
  Database,
  RefreshCw,
  SearchCheck,
  Sparkles,
  XCircle,
} from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import {
  AdminSearchReindexResult,
  AdminSearchStatus,
  extractErrorMessage,
  zyntroApi,
} from "@/lib/api";
import { formatNumber } from "@/lib/format";

function formatTimestamp(isoString: string | null, locale: "en" | "ar", fallbackText: string): string {
  if (!isoString) return fallbackText;
  const date = new Date(isoString);
  if (Number.isNaN(date.getTime())) return isoString;
  return new Intl.DateTimeFormat(locale === "ar" ? "ar-EG-u-nu-latn" : "en-US", {
    year: "numeric",
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
  }).format(date);
}

export function SearchIndexManager({
  onFeedback,
}: {
  onFeedback: (msg: string | null, err: string | null) => void;
}) {
  const { locale, t } = useApp();
  const [status, setStatus] = useState<AdminSearchStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [reindexing, setReindexing] = useState(false);
  const [lastResult, setLastResult] = useState<AdminSearchReindexResult | null>(null);
  const loadSeqRef = useRef(0);
  const mountedRef = useRef(true);
  const statusAbortRef = useRef<AbortController | null>(null);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      statusAbortRef.current?.abort();
    };
  }, []);

  const loadStatus = useCallback(
    async (silent = false) => {
      const reqSeq = ++loadSeqRef.current;
      statusAbortRef.current?.abort();
      const controller = new AbortController();
      statusAbortRef.current = controller;

      if (!silent && mountedRef.current) {
        setLoading(true);
        onFeedback(null, null);
      }
      try {
        const res = await zyntroApi.adminGetSearchStatus({ signal: controller.signal });
        if (!mountedRef.current || controller.signal.aborted || reqSeq !== loadSeqRef.current) return;
        if (res.data) {
          setStatus(res.data);
        }
      } catch (err) {
        if (err instanceof DOMException && err.name === "AbortError") return;
        if (!mountedRef.current || reqSeq !== loadSeqRef.current) return;
        onFeedback(null, extractErrorMessage(err, t.searchStatusLoadError));
      } finally {
        if (mountedRef.current && !controller.signal.aborted && reqSeq === loadSeqRef.current) {
          setLoading(false);
        }
      }
    },
    [onFeedback, t.searchStatusLoadError]
  );

  useEffect(() => {
    loadStatus(false);
  }, [loadStatus]);

  useEffect(() => {
    if (!status?.reindexInProgress) return;
    const interval = setInterval(() => {
      loadStatus(true);
    }, 3000);
    return () => clearInterval(interval);
  }, [status?.reindexInProgress, loadStatus]);

  const handleReindex = async () => {
    if (!mountedRef.current) return;
    setReindexing(true);
    onFeedback(null, null);
    try {
      const res = await zyntroApi.adminReindexSearch();
      if (!mountedRef.current) return;
      if (res.data) {
        setLastResult(res.data);
        const docs = formatNumber(res.data.indexedDocuments);
        const ms = formatNumber(res.data.durationMs);
        const msg =
          locale === "ar"
            ? `تمت إعادة فهرسة ${docs} منتجاً في ${res.data.collectionName} (${ms} ${t.searchTimeLabel}).`
            : `Reindexed ${docs} documents into ${res.data.collectionName} (${ms} ${t.searchTimeLabel}).`;
        onFeedback(msg, null);
      }
      await loadStatus(true);
    } catch (err) {
      if (!mountedRef.current) return;
      onFeedback(null, extractErrorMessage(err, t.searchReindexFailedError));
      await loadStatus(true);
    } finally {
      if (mountedRef.current) {
        setReindexing(false);
      }
    }
  };

  const busy = reindexing || Boolean(status?.reindexInProgress);
  const docDelta =
    status !== null ? status.indexedDocuments - status.mongoPublishedVisibleCount : 0;

  return (
    <div className="rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-5 space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[var(--border-hairline)] pb-4">
        <div>
          <h2 className="text-sm font-medium text-[var(--text-primary)]">{t.searchIndexTitle}</h2>
          <p className="text-xs text-[var(--text-muted)] mt-0.5">{t.searchIndexSubtitle}</p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button
            type="button"
            size="sm"
            variant="secondary"
            disabled={loading || busy}
            onClick={() => loadStatus(false)}
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} strokeWidth={1.5} />
            <span>{t.refreshStatus}</span>
          </Button>
          <Button
            type="button"
            size="sm"
            variant="primary"
            disabled={loading || busy || status?.enabled === false}
            onClick={handleReindex}
          >
            <Sparkles className={`h-3.5 w-3.5 ${busy ? "animate-pulse" : ""}`} strokeWidth={1.5} />
            <span>{busy ? t.reindexingLabel : t.reindexCatalog}</span>
          </Button>
        </div>
      </div>

      {loading && !status ? (
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 6 }).map((_, idx) => (
            <div
              key={idx}
              className="h-24 rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] animate-pulse"
            />
          ))}
        </div>
      ) : status ? (
        <>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {/* Health & Engine */}
            <div className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-4 space-y-2">
              <div className="flex items-center justify-between text-xs text-[var(--text-muted)]">
                <span>{t.searchHealthyLabel}</span>
                <Activity className="h-4 w-4 text-[var(--text-muted)]" strokeWidth={1.5} />
              </div>
              <div className="flex items-center gap-2">
                {status.healthy ? (
                  <CheckCircle2 className="h-4 w-4 text-[var(--positive)] shrink-0" strokeWidth={1.75} />
                ) : (
                  <XCircle className="h-4 w-4 text-[var(--negative)] shrink-0" strokeWidth={1.75} />
                )}
                <span
                  className={`text-sm font-semibold ${
                    status.healthy ? "text-[var(--positive)]" : "text-[var(--negative)]"
                  }`}
                >
                  {status.healthy ? t.healthyText : t.unhealthyText}
                </span>
                <span className="text-xs text-[var(--text-muted)]">
                  · {t.searchEnabledLabel}: {status.enabled ? t.enabledText : t.disabledText}
                </span>
              </div>
            </div>

            {/* Sync Parity */}
            <div className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-4 space-y-2">
              <div className="flex items-center justify-between text-xs text-[var(--text-muted)]">
                <span>{t.searchSyncLabel}</span>
                <SearchCheck className="h-4 w-4 text-[var(--text-muted)]" strokeWidth={1.5} />
              </div>
              <div className="flex items-center gap-2">
                <span
                  className={`text-sm font-semibold ${
                    status.reindexInProgress
                      ? "text-[var(--accent)]"
                      : status.inSync
                        ? "text-[var(--positive)]"
                        : "text-[var(--negative)]"
                  }`}
                >
                  {status.reindexInProgress
                    ? t.reindexInProgressText
                    : status.inSync
                      ? t.inSyncText
                      : t.outOfSyncText}
                </span>
                {!status.inSync && !status.reindexInProgress && docDelta !== 0 && (
                  <span className="font-mono-tabular text-xs text-[var(--text-muted)]" dir="ltr">
                    ({docDelta > 0 ? `+${docDelta}` : docDelta})
                  </span>
                )}
              </div>
            </div>

            {/* Document Counts */}
            <div className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-4 space-y-2">
              <div className="flex items-center justify-between text-xs text-[var(--text-muted)]">
                <span>
                  {t.searchIndexedDocsLabel} / {t.searchMongoDocsLabel}
                </span>
                <Database className="h-4 w-4 text-[var(--text-muted)]" strokeWidth={1.5} />
              </div>
              <div className="font-mono-tabular text-base font-semibold text-[var(--text-primary)]" dir="ltr">
                {formatNumber(status.indexedDocuments)}{" "}
                <span className="text-xs font-normal text-[var(--text-muted)]">
                  / {formatNumber(status.mongoPublishedVisibleCount)}
                </span>
              </div>
            </div>

            {/* Alias & Active Collection */}
            <div className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-4 space-y-1.5">
              <div className="text-xs text-[var(--text-muted)]">{t.searchAliasLabel}</div>
              <div className="font-mono-tabular text-xs font-medium text-[var(--text-primary)] truncate" dir="ltr">
                {status.aliasName}
              </div>
              <div className="pt-1 text-[11px] text-[var(--text-muted)]">
                {t.searchCollectionLabel}:{" "}
                <span className="font-mono-tabular text-[var(--text-secondary)]" dir="ltr">
                  {status.activeCollection ?? "—"}
                </span>
              </div>
            </div>

            {/* Synonyms */}
            <div className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-4 space-y-1.5">
              <div className="text-xs text-[var(--text-muted)]">{t.searchSynonymsLabel}</div>
              <div className="font-mono-tabular text-base font-semibold text-[var(--text-primary)]" dir="ltr">
                {formatNumber(status.synonymCount)}
              </div>
            </div>

            {/* Last Reindex */}
            <div className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-4 space-y-1.5">
              <div className="text-xs text-[var(--text-muted)]">{t.searchLastReindexedLabel}</div>
              <div className="text-xs font-medium text-[var(--text-primary)]">
                {formatTimestamp(status.lastReindexedAt, locale, t.neverText)}
              </div>
              {status.lastReindexDurationMs !== null && (
                <div className="text-[11px] text-[var(--text-muted)]">
                  {t.searchDurationLabel}:{" "}
                  <span className="font-mono-tabular text-[var(--text-secondary)]" dir="ltr">
                    {formatNumber(status.lastReindexDurationMs)} {t.searchTimeLabel}
                  </span>
                </div>
              )}
            </div>
          </div>

          {lastResult && (
            <div className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-raised)]/60 p-4 text-xs space-y-1">
              <div className="font-medium text-[var(--text-primary)]">
                {lastResult.collectionName}
              </div>
              <div className="flex flex-wrap gap-x-5 gap-y-1 text-[var(--text-secondary)] font-mono-tabular" dir="ltr">
                <span>
                  {t.searchReindexIndexedLabel}: {formatNumber(lastResult.indexedDocuments)}
                </span>
                <span>
                  {t.searchReindexFailedLabel}: {formatNumber(lastResult.failedDocuments)}
                </span>
                <span>
                  {t.searchReindexSynonymsLabel}: {formatNumber(lastResult.synonymsSeeded)}
                </span>
                <span>
                  {t.searchReindexDurationLabel}: {formatNumber(lastResult.durationMs)} {t.searchTimeLabel}
                </span>
                <span>
                  {t.searchReindexCompletedLabel}:{" "}
                  {formatTimestamp(lastResult.completedAt, locale, "—")}
                </span>
              </div>
            </div>
          )}
        </>
      ) : (
        <div className="py-10 text-center text-xs text-[var(--text-muted)]">
          {t.searchStatusUnavailable}
        </div>
      )}
    </div>
  );
}
