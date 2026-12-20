"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { useApp } from "@/context/AppContext";
import { AdminUserDto, adminApi, StaffRole } from "@/lib/adminApi";
import { AdminPagination } from "@/components/admin/AdminPagination";
import {
  adminCardClass,
  adminCompactInputClass,
  adminInputClass,
  adminLabelClass,
  adminSelectClass,
  adminTableWrapClass,
  extractErrorMessage,
} from "@/components/admin/adminStyles";
import { AdminStatusPill, translateRole } from "@/components/admin/AdminStatusBadge";

const ROLES: StaffRole[] = ["CUSTOMER", "SUPPORT", "CATALOG_MANAGER", "SUPER_ADMIN"];

export default function AdminUsersPage() {
  const { user: currentUser, t } = useApp();
  const [roleFilter, setRoleFilter] = useState<StaffRole | "">("");
  const [query, setQuery] = useState("");
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [users, setUsers] = useState<AdminUserDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [editing, setEditing] = useState<AdminUserDto | null>(null);
  const [targetRole, setTargetRole] = useState<StaffRole>("CUSTOMER");
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const abortRef = useRef<AbortController | null>(null);
  const seqRef = useRef(0);

  const loadUsers = useCallback(async () => {
    const seq = ++seqRef.current;
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setErrorMsg(null);
    try {
      const res = await adminApi.listUsers(
        { role: roleFilter, q: query, page, size: 20 },
        { signal: controller.signal }
      );
      if (controller.signal.aborted || seq !== seqRef.current) return;
      setUsers(res.data?.items ?? []);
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
  }, [roleFilter, query, page, t.adminLoadFailedError]);

  useEffect(() => {
    const timer = setTimeout(() => void loadUsers(), 180);
    return () => {
      clearTimeout(timer);
      abortRef.current?.abort();
    };
  }, [loadUsers]);

  const openRoleEditor = (u: AdminUserDto) => {
    setEditing(u);
    setTargetRole(u.role);
    setReason("");
    setStatusMsg(null);
    setErrorMsg(null);
  };

  const handleSaveRole = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editing) return;
    if (!reason.trim()) {
      setErrorMsg(t.adminReasonRequiredError);
      return;
    }
    setSaving(true);
    setStatusMsg(null);
    setErrorMsg(null);
    try {
      await adminApi.updateUserRole(editing.id, { role: targetRole, reason: reason.trim() });
      setEditing(null);
      setStatusMsg(t.adminRoleUpdatedSuccess);
      await loadUsers();
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, t.adminActionFailedError));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold text-[var(--text-primary)]">{t.adminUsersTitle}</h1>
          <p className="text-xs text-[var(--text-secondary)] mt-0.5">{t.adminUsersSubtitle}</p>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <input
            type="text"
            value={query}
            onChange={(e) => {
              setQuery(e.target.value);
              setPage(0);
            }}
            placeholder={t.adminUsersSearchPlaceholder}
            className={`${adminCompactInputClass} w-56`}
          />
          <select
            value={roleFilter}
            onChange={(e) => {
              setRoleFilter(e.target.value as StaffRole | "");
              setPage(0);
            }}
            className={adminSelectClass}
          >
            <option value="">{t.adminAllRoles}</option>
            {ROLES.map((r) => (
              <option key={r} value={r}>
                {translateRole(r, t)}
              </option>
            ))}
          </select>
          <Button size="sm" variant="secondary" disabled={loading} onClick={() => void loadUsers()}>
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
            <span>{t.adminRefreshBtn}</span>
          </Button>
        </div>
      </div>

      {statusMsg && <p className="text-xs font-medium text-[var(--positive)]">{statusMsg}</p>}
      {errorMsg && <p className="text-xs font-medium text-[var(--negative)]">{errorMsg}</p>}

      {editing && (
        <form onSubmit={handleSaveRole} className={`${adminCardClass} space-y-3`}>
          <p className="text-sm font-bold text-[var(--text-primary)]">
            {t.adminChangeRoleBtn}: {editing.fullName} (<bdi dir="ltr">{editing.email}</bdi>)
          </p>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <label className={adminLabelClass}>{t.adminRoleCol}</label>
              <select className={`${adminSelectClass} w-full`} value={targetRole} onChange={(e) => setTargetRole(e.target.value as StaffRole)}>
                {ROLES.map((r) => (
                  <option key={r} value={r}>
                    {translateRole(r, t)}
                  </option>
                ))}
              </select>
            </div>
            <div>
              <label className={adminLabelClass}>{t.adminReasonLabel} *</label>
              <input
                type="text"
                required
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder={t.adminReasonPlaceholder}
                className={adminInputClass}
              />
            </div>
          </div>
          <div className="flex gap-2">
            <Button type="submit" size="sm" disabled={saving}>{t.adminSaveBtn}</Button>
            <Button type="button" size="sm" variant="secondary" onClick={() => setEditing(null)}>{t.adminCancelBtn}</Button>
          </div>
        </form>
      )}

      <div className={adminTableWrapClass}>
        <table className="w-full text-start text-xs">
          <thead className="bg-[var(--bg-raised)] text-[var(--text-muted)]">
            <tr>
              <th className="px-4 py-3 font-medium">{t.adminUserCol}</th>
              <th className="px-4 py-3 font-medium">{t.adminPhoneCol}</th>
              <th className="px-4 py-3 font-medium">{t.adminVerifiedCol}</th>
              <th className="px-4 py-3 font-medium">{t.adminRoleCol}</th>
              <th className="px-4 py-3 font-medium text-end">{t.adminActionsCol}</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--border-hairline)]">
            {loading && users.length === 0 ? (
              <tr>
                <td colSpan={5} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminLoadingText}</td>
              </tr>
            ) : users.length === 0 ? (
              <tr>
                <td colSpan={5} className="px-4 py-8 text-center text-[var(--text-muted)]">{t.adminNoDataText}</td>
              </tr>
            ) : (
              users.map((u) => {
                const isSelf = currentUser?.id === u.id;
                return (
                  <tr key={u.id}>
                    <td className="px-4 py-3">
                      <p className="font-semibold text-[var(--text-primary)]">{u.fullName}</p>
                      <p className="text-[11px] text-[var(--text-muted)]"><bdi dir="ltr">{u.email}</bdi></p>
                    </td>
                    <td className="px-4 py-3 font-mono-tabular text-[var(--text-secondary)]">
                      <bdi dir="ltr">{u.phoneE164 ?? "—"}</bdi>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap gap-1">
                        {u.emailVerified && (
                          <AdminStatusPill tone="positive">{t.adminEmailVerifiedBadge}</AdminStatusPill>
                        )}
                        {u.phoneVerified && (
                          <AdminStatusPill tone="positive">{t.adminPhoneVerifiedBadge}</AdminStatusPill>
                        )}
                        {!u.emailVerified && !u.phoneVerified && (
                          <AdminStatusPill tone="neutral">—</AdminStatusPill>
                        )}
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <AdminStatusPill tone={u.role === "SUPER_ADMIN" ? "accent" : u.role === "CUSTOMER" ? "neutral" : "warning"}>
                        {translateRole(u.role, t)}
                      </AdminStatusPill>
                    </td>
                    <td className="px-4 py-3 text-end">
                      <Button
                        size="sm"
                        variant="secondary"
                        disabled={isSelf}
                        onClick={() => openRoleEditor(u)}
                      >
                        {t.adminChangeRoleBtn}
                      </Button>
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
      <AdminPagination page={page} totalPages={totalPages} onPageChange={setPage} />
    </div>
  );
}
