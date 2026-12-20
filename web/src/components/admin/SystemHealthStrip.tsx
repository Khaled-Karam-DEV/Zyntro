"use client";

import React, { useEffect, useRef, useState } from "react";
import { Activity } from "lucide-react";
import { useApp } from "@/context/AppContext";
import { AdminSystemHealthDto, adminApi } from "@/lib/adminApi";
import { formatNumber } from "@/lib/format";
import { adminCardClass } from "@/components/admin/adminStyles";

const COMPONENT_ORDER = ["postgres", "mongodb", "redis", "typesense", "mediaStorage"] as const;

function formatUptime(totalSeconds: number): string {
  const safe = Math.max(0, Math.floor(totalSeconds));
  const hours = Math.floor(safe / 3600);
  const minutes = Math.floor((safe % 3600) / 60);
  if (hours > 0) return `${hours}h ${minutes}m`;
  if (minutes > 0) return `${minutes}m`;
  return `${safe}s`;
}

function statusBadgeStyle(status: string): string {
  if (status === "UP") return "bg-[var(--bg-raised)] text-emerald-600 dark:text-emerald-400";
  if (status === "DEGRADED" || status === "DISABLED") return "bg-[var(--bg-raised)] text-amber-600 dark:text-amber-400";
  return "bg-[var(--bg-raised)] text-[var(--negative)]";
}

function statusDotStyle(status: string): string {
  if (status === "UP") return "bg-emerald-500";
  if (status === "DEGRADED" || status === "DISABLED") return "bg-amber-500";
  return "bg-[var(--negative)]";
}

export function SystemHealthStrip({ refreshKey }: { refreshKey: number }) {
  const { t } = useApp();
  const [health, setHealth] = useState<AdminSystemHealthDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const seqRef = useRef(0);

  useEffect(() => {
    const seq = ++seqRef.current;
    const controller = new AbortController();
    setLoading(true);
    setFailed(false);

    void adminApi
      .getSystemHealth({ signal: controller.signal })
      .then((res) => {
        if (controller.signal.aborted || seq !== seqRef.current) return;
        setHealth(res.data ?? null);
      })
      .catch((err) => {
        if (err instanceof DOMException && err.name === "AbortError") return;
        if (seq !== seqRef.current) return;
        setFailed(true);
      })
      .finally(() => {
        if (!controller.signal.aborted && seq === seqRef.current) {
          setLoading(false);
        }
      });

    return () => controller.abort();
  }, [refreshKey]);

  const labelForStatus = (status: string): string => {
    if (status === "UP") return t.adminSystemHealthStatusUp;
    if (status === "DEGRADED") return t.adminSystemHealthStatusDegraded;
    if (status === "DISABLED") return t.adminSystemHealthDisabled;
    return t.adminSystemHealthStatusDown;
  };

  const labelForComponent = (key: string): string => {
    switch (key) {
      case "postgres":
        return t.adminCompPostgres;
      case "mongodb":
        return t.adminCompMongodb;
      case "redis":
        return t.adminCompRedis;
      case "typesense":
        return t.adminCompTypesense;
      default:
        return t.adminCompMedia;
    }
  };

  const usedMb = health ? Math.round(health.jvmHeapUsedBytes / (1024 * 1024)) : 0;
  const maxMb = health ? Math.round(health.jvmHeapMaxBytes / (1024 * 1024)) : 0;

  return (
    <section className={`${adminCardClass} space-y-4`}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Activity className="h-4 w-4 text-[var(--accent)]" />
          <h2 className="text-sm font-bold text-[var(--text-primary)]">{t.adminSystemHealthTitle}</h2>
          {health && (
            <span className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-[11px] font-semibold ${statusBadgeStyle(health.overallStatus)}`}>
              <span className={`h-1.5 w-1.5 rounded-full ${statusDotStyle(health.overallStatus)}`} />
              {labelForStatus(health.overallStatus)}
            </span>
          )}
        </div>
        {health && (
          <div className="flex flex-wrap items-center gap-4 text-[11px] text-[var(--text-muted)]">
            <span>
              {t.adminSystemHealthUptime}:{" "}
              <bdi dir="ltr" className="font-mono-tabular font-semibold text-[var(--text-primary)]">
                {formatUptime(health.uptimeSeconds)}
              </bdi>
            </span>
            <span>
              {t.adminSystemHealthHeap}:{" "}
              <bdi dir="ltr" className="font-mono-tabular font-semibold text-[var(--text-primary)]">
                {formatNumber(usedMb, 0)} / {formatNumber(maxMb, 0)} MB
              </bdi>
            </span>
          </div>
        )}
      </div>

      {failed && health && (
        <p className="rounded-[10px] bg-[var(--bg-raised)] px-3 py-2 text-xs font-medium text-[var(--negative)]">
          {t.adminSystemHealthUnavailable}
        </p>
      )}

      {loading && !health ? (
        <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3 lg:grid-cols-5">
          {COMPONENT_ORDER.map((key) => (
            <div key={key} className="h-14 rounded-[12px] bg-[var(--bg-raised)] animate-pulse" />
          ))}
        </div>
      ) : failed && !health ? (
        <p className="text-xs text-[var(--negative)]">{t.adminSystemHealthUnavailable}</p>
      ) : health ? (
        <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3 lg:grid-cols-5">
          {COMPONENT_ORDER.map((key) => {
            const comp = health.components[key];
            const status = comp?.status ?? "DISABLED";
            const latency = comp?.latencyMs ?? 0;
            return (
              <div
                key={key}
                className="flex flex-col justify-between gap-1.5 rounded-[12px] bg-[var(--bg-raised)] px-3.5 py-2.5"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="text-xs font-semibold text-[var(--text-primary)]">
                    {labelForComponent(key)}
                  </span>
                  <span className={`h-2 w-2 shrink-0 rounded-full ${statusDotStyle(status)}`} />
                </div>
                <div className="flex items-center justify-between gap-2 text-[11px] text-[var(--text-muted)]">
                  <span>{labelForStatus(status)}</span>
                  {status !== "DISABLED" && (
                    <bdi dir="ltr" className="font-mono-tabular font-medium text-[var(--text-secondary)]">
                      {formatNumber(latency, 0)} ms
                    </bdi>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      ) : null}
    </section>
  );
}
