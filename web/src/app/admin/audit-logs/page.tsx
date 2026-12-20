"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { RefreshCw, X } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { AdminAuditLogDto, adminApi } from "@/lib/adminApi";
import { AdminPagination } from "@/components/admin/AdminPagination";
import {
  adminCardClass,
  adminInputClass,
  adminLabelClass,
  adminTableWrapClass,
  extractErrorMessage,
} from "@/components/admin/adminStyles";
import { AdminStatusPill, translateRole } from "@/components/admin/AdminStatusBadge";

function formatAuditTime(iso: string, locale: "en" | "ar"): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return new Intl.DateTimeFormat(locale === "ar" ? "ar-EG-u-nu-latn" : "en-US", {
    year: "numeric",
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
  }).format(date);
}

export default function AdminAuditLogsPage() {
  const { locale, t } = useApp();
  const [action, setAction] = useState("");
  const [entityType, setEntityType] = useState("");
  const [actorEmail, setActorEmail] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [logs, setLogs] = useState<AdminAuditLogDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [inspected, setInspected] = useState<AdminAuditLogDto | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const abortRef = useRef<AbortController | null>(null);
  const seqRef = useRef(0);

  const loadLogs = useCallback(async () => {
    const seq = ++seqRef.current;
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await adminApi.listAuditLogs(
        {
          action,
          entityType,
          actorEmail,
          from: from ? `${from}T00:00:00Z` : undefined,
          to: to ? `${to}T23:59:59Z` : undefined,
          page,
          size: 20,
        },
        { signal: controller.signal }
      );
      if (controller.signal.aborted || seq !== seqRef.current) return;
      setLogs(res.data?.items ?? []);
      setTotalPages(res.data?.totalPages ?? 0);
    } catch (err) {
      if (err instanceof DOMException && err.name === "AbortError") return;
      if (seq !== seqRef.current) return;
      setErrorMsg(extractErrorMessage(err, t.adminLoadFailedError));
    } finally {
      if (!controller.signal.aborted && seq === seqRef.current) {
        setLoading(false);
      }
    }
  }, [action, entityType, actorEmail, from, to, page, t.adminLoadFailedError]);

  useEffect(() => {
    const timer = setTimeout(() => void loadLogs(), 200);
    return () => {
      clearTimeout(timer);
      abortRef.current?.abort();
    };
  }, [loadLogs]);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminAuditTitle}</h1>
          <p className="text-xs text-[var(--text-secondary)] mt-0.5">{t.adminAuditSubtitle}</p>
        </div>
        <Button size="sm" variant="secondary" disabled={loading} onClick={() => void loadLogs()}>
          <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
          <span>{t.adminRefreshBtn}</span>
        </Button>
      </div>

      <div className={`${adminCardClass} grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5`}>
        <div>
          <label className={adminLabelClass}>{t.adminAuditFilterAction}</label>
          <input dir="ltr" className={adminInputClass} value={action} onChange={(e) => { setAction(e.target.value); setPage(0); }} placeholder="ORDER_STATUS_CHANGE" />
        </div>
        <div>
          <label className={adminLabelClass}>{t.adminAuditFilterEntity}</label>
          <input dir="ltr" className={adminInputClass} value={entityType} onChange={(e) => { setEntityType(e.target.value); setPage(0); }} placeholder="ORDER" />
        </div>
        <div>
          <label className={adminLabelClass}>{t.adminAuditFilterEmail}</label>
          <input dir="ltr" className={adminInputClass} value={actorEmail} onChange={(e) => { setActorEmail(e.target.value); setPage(0); }} placeholder="admin@zyntro.eg" />
        </div>
        <div>
          <label className={adminLabelClass}>{t.adminAuditFilterFrom}</label>
          <input type="date" dir="ltr" className={adminInputClass} value={from} onChange={(e) => { setFrom(e.target.value); setPage(0); }} />
        </div>
        <div>
          <label className={adminLabelClass}>{t.adminAuditFilterTo}</label>
          <input type="date" dir="ltr" className={adminInputClass} value={to} onChange={(e) => { setTo(e.target.value); setPage(0); }} />
        </div>
      </div>

      {errorMsg && <p className="text-xs font-medium text-[var(--negative)]">{errorMsg}</p>}

      {inspected && (
        <div className={`${adminCardClass} space-y-3`}>
          <div className="flex items-center justify-between gap-2">
            <div>
              <p className="text-sm font-bold text-[var(--text-primary)]">
                <bdi dir="ltr">{inspected.action}</bdi> — <bdi dir="ltr">{inspected.entityType}</bdi>
              </p>
              <p className="text-[11px] text-[var(--text-muted)]">
                <bdi dir="ltr">{inspected.entityId ?? "—"}</bdi> · <bdi dir="ltr">{inspected.actorEmail ?? "—"}</bdi>
              </p>
            </div>
            <button
              type="button"
              onClick={() => setInspected(null)}
              aria-label={t.adminAuditCloseSnapshot}
              className="rounded-[8px] p-1.5 text-[var(--text-muted)] hover:bg-[var(--bg-raised)] cursor-pointer"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
          <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
            <div className="space-y-1">
              <p className="text-xs font-semibold text-[var(--text-secondary)]">{t.adminAuditBeforeLabel}</p>
              <pre dir="ltr" className="max-h-72 overflow-auto rounded-[10px] bg-[var(--bg-canvas)] p-3 text-[11px] text-[var(--text-primary)]">
                {JSON.stringify(inspected.beforeSnapshot ?? {}, null, 2)}
              </pre>
            </div>
            <div className="space-y-1">
              <p className="text-xs font-semibold text-[var(--text-secondary)]">{t.adminAuditAfterLabel}</p>
              <pre dir="ltr" className="max-h-72 overflow-auto rounded-[10px] bg-[var(--bg-canvas)] p-3 text-[11px] text-[var(--text-primary)]">
                {JSON.stringify(inspected.afterSnapshot ?? {}, null, 2)}
              </pre>
            </div>
          </div>
        </div>
      )}

      <div className={adminTableWrapClass}>
        <table className="w-full text-start text-xs">
          <thead className="bg-[var(--bg-raised)] text-[var(--text-muted)]">
            <tr>
              <th className="px-4 py-3 font-medium">{t.adminAuditTimeCol}</th>
              <th className="px-4 py-3 font-medium">{t.adminAuditActorCol}</th>
              <th className="px-4 py-3 font-medium">{t.adminAuditActionCol}</th>
              <th className="px-4 py-3 font-medium">{t.adminAuditEntityCol}</th>
              <th className="px-4 py-3 font-medium">{t.adminAuditIpCol}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminActionsCol}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-hairline)]">
            {loading && logs.length === 0 ? (
              <tr>
                <td colSpan={6} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminLoadingText}</td>
              </tr>
            ) : logs.length === 0 ? (
              <tr>
                <td colSpan={6} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminNoDataText}</td>
              </tr>
            ) : (
              logs.map((log) => (
                <tr key={log.id}>
                  <td className="px-4 py-3 font-mono-tabular text-[var(--text-secondary)] whitespace-nowrap">
                    <bdi dir="ltr">{formatAuditTime(log.createdAt, locale)}</bdi>
                  </td>
                  <td className="px-4 py-3">
                    <p className="font-medium text-[var(--text-primary)]"><bdi dir="ltr">{log.actorEmail ?? "—"}</bdi></p>
                    {log.actorRole && (
                      <p className="text-[11px] text-[var(--text-muted)]">{translateRole(log.actorRole, t)}</p>
                    )}
                  </td>
                  <td className="px-4 py-3">
                    <AdminStatusPill tone="accent">
                      <bdi dir="ltr">{log.action}</bdi>
                    </AdminStatusPill>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-[var(--text-secondary)]">
                    <bdi dir="ltr">{log.entityType}{log.entityId ? `:${log.entityId.slice(0, 8)}` : ""}</bdi>
                  </td>
                  <td className="px-4 py-3 font-mono-tabular text-[var(--text-muted)]">
                    <bdi dir="ltr">{log.ipAddress ?? "—"}</bdi>
                  </td>
                  <td className="px-4 py-3 text-end">
                    <Button size="sm" variant="secondary" onClick={() => setInspected(log)}>
                      {t.adminAuditInspectBtn}
                    </Button>
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
      <AdminPagination page={page} totalPages={totalPages} onPageChange={setPage} />
    </div>
  );
}
