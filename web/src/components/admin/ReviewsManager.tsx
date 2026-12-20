"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { CheckCircle2, EyeOff, ShieldCheck } from "lucide-react";
import { Button } from "@/components/ui/Button";
import { AdminReview, ReviewStatus, zyntroApi } from "@/lib/api";
import { AdminPagination } from "./AdminPagination";
import { adminInputClass, extractErrorMessage } from "./adminStyles";
import { formatDateShort } from "@/lib/format";

export function ReviewsManager({
  onFeedback,
  canVerify = true,
}: {
  onFeedback: (msg: string | null, err: string | null) => void;
  canVerify?: boolean;
}) {
  const [reviews, setReviews] = useState<AdminReview[]>([]);
  const [statusFilter, setStatusFilter] = useState<ReviewStatus | "">("");
  const [verifiedFilter, setVerifiedFilter] = useState<"" | "true" | "false">("");
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const loadSeqRef = useRef(0);

  const load = useCallback(async () => {
    const reqSeq = ++loadSeqRef.current;
    setLoading(true);
    try {
      const res = await zyntroApi.adminListReviews({
        status: statusFilter === "" ? undefined : statusFilter,
        verifiedPurchase: verifiedFilter === "" ? undefined : verifiedFilter === "true",
        page,
        size: 15,
      });
      if (reqSeq !== loadSeqRef.current) return;
      if (res.data) {
        setReviews(res.data.items);
        setTotalPages(Math.max(1, res.data.totalPages));
      }
    } catch (err) {
      if (reqSeq !== loadSeqRef.current) return;
      onFeedback(null, extractErrorMessage(err, "Failed to load reviews."));
    } finally {
      if (reqSeq === loadSeqRef.current) {
        setLoading(false);
      }
    }
  }, [statusFilter, verifiedFilter, page, onFeedback]);

  useEffect(() => {
    load();
  }, [load]);

  const handleToggleVerified = async (review: AdminReview) => {
    setBusyId(review.id);
    try {
      await zyntroApi.adminToggleReviewVerify(review.id, !review.verifiedPurchase);
      onFeedback(
        `Marked review by ${review.authorName} as ${!review.verifiedPurchase ? "Verified Purchase" : "Unverified"}.`,
        null
      );
      await load();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, "Failed to update verification status."));
    } finally {
      setBusyId(null);
    }
  };

  const handleModerate = async (review: AdminReview, nextStatus: ReviewStatus) => {
    if (nextStatus === "HIDDEN" && !window.confirm(`Hide review "${review.title}" by ${review.authorName}?`)) {
      return;
    }
    setBusyId(review.id);
    try {
      await zyntroApi.adminModerateReview(review.id, nextStatus);
      onFeedback(`Review status updated to ${nextStatus}.`, null);
      await load();
    } catch (err) {
      onFeedback(null, extractErrorMessage(err, "Moderation update failed."));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="rounded-[12px] border border-[var(--border-hairline)] bg-[var(--bg-surface)] p-5 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-sm font-medium text-[var(--text-primary)]">
            PostgreSQL Reviews & Verified Purchase Toggle
          </h2>
          <p className="text-xs text-[var(--text-muted)]">
            Test verified badges and moderate customer reviews; changes recompute MongoDB ratingSummary automatically.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <select
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as ReviewStatus | "");
              setPage(0);
            }}
            className={adminInputClass}
          >
            <option value="">All statuses</option>
            <option value="PUBLISHED">PUBLISHED</option>
            <option value="HIDDEN">HIDDEN</option>
            <option value="DELETED">DELETED</option>
          </select>
          <select
            value={verifiedFilter}
            onChange={(e) => {
              setVerifiedFilter(e.target.value as "" | "true" | "false");
              setPage(0);
            }}
            className={adminInputClass}
          >
            <option value="">All verification</option>
            <option value="true">Verified only</option>
            <option value="false">Unverified only</option>
          </select>
        </div>
      </div>

      {loading ? (
        <div className="py-10 text-center text-xs text-[var(--text-muted)]">Loading reviews...</div>
      ) : reviews.length === 0 ? (
        <div className="py-10 text-center text-xs text-[var(--text-muted)]">No reviews found.</div>
      ) : (
        <div className="space-y-2.5">
          {reviews.map((rev) => (
            <div
              key={rev.id}
              className="rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-canvas)] p-3.5 flex flex-wrap items-start justify-between gap-3"
            >
              <div className="space-y-1 max-w-2xl">
                <div className="flex flex-wrap items-center gap-2 text-xs">
                  <span className="font-medium text-[var(--text-primary)]">{rev.authorName}</span>
                  <span className="font-mono-tabular text-[var(--accent)]">{rev.rating} / 5</span>
                  <span
                    className={`text-xs font-medium ${
                      rev.status === "PUBLISHED"
                        ? "text-[var(--positive)]"
                        : rev.status === "DELETED"
                          ? "text-[var(--negative)]"
                          : "text-[var(--text-muted)]"
                    }`}
                  >
                    {rev.status}
                  </span>
                  {rev.verifiedPurchase && (
                    <span className="inline-flex items-center gap-1 text-xs font-medium text-[var(--positive)]">
                      <CheckCircle2 className="h-3.5 w-3.5" /> Verified Purchase
                    </span>
                  )}
                  <span className="text-[11px] font-mono-tabular text-[var(--text-muted)]">
                    {formatDateShort(rev.createdAt, "en")}
                  </span>
                </div>
                <div className="text-xs font-medium text-[var(--text-primary)]">{rev.title}</div>
                <p className="text-xs text-[var(--text-secondary)]">{rev.comment}</p>
              </div>

              <div className="flex items-center gap-2">
                {canVerify && (
                  <Button size="sm" variant="secondary" disabled={busyId === rev.id} onClick={() => handleToggleVerified(rev)}>
                    <ShieldCheck className="h-3.5 w-3.5 me-1" />
                    {rev.verifiedPurchase ? "Unverify" : "Verify"}
                  </Button>
                )}
                <Button
                  size="sm"
                  variant="secondary"
                  disabled={busyId === rev.id}
                  onClick={() =>
                    handleModerate(rev, rev.status === "PUBLISHED" ? "HIDDEN" : "PUBLISHED")
                  }
                >
                  <EyeOff className="h-3.5 w-3.5 me-1" />
                  {rev.status === "PUBLISHED" ? "Hide" : "Publish"}
                </Button>
              </div>
            </div>
          ))}
        </div>
      )}

      <AdminPagination page={page} totalPages={totalPages} onPageChange={setPage} />
    </div>
  );
}
