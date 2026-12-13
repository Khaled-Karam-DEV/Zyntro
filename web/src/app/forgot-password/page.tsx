"use client";

import React, { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { CheckCircle2 } from "lucide-react";
import { AuthShell, inputClassName } from "@/components/auth/AuthShell";
import { Button } from "@/components/ui/Button";
import { zyntroApi } from "@/lib/api";

function ForgotPasswordInner() {
  const params = useSearchParams();
  const tokenFromUrl = params.get("token") ?? "";

  const [email, setEmail] = useState("");
  const [token, setToken] = useState(tokenFromUrl);
  const [newPassword, setNewPassword] = useState("");
  const [step, setStep] = useState<"request" | "confirm" | "done">(tokenFromUrl ? "confirm" : "request");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (tokenFromUrl) {
      window.history.replaceState(null, "", window.location.pathname);
    }
  }, [tokenFromUrl]);

  async function handleRequest(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      await zyntroApi.forgotPassword(email);
      setStep("confirm");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to send reset link.");
    } finally {
      setLoading(false);
    }
  }

  async function handleConfirm(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      await zyntroApi.resetPassword({ token, newPassword });
      setStep("done");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Reset failed.");
    } finally {
      setLoading(false);
    }
  }

  if (step === "done") {
    return (
      <div className="space-y-4 text-center py-2">
        <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-[10px] bg-emerald-500/10 text-[var(--positive)]">
          <CheckCircle2 className="h-4 w-4 text-[var(--positive)]" strokeWidth={1.5} />
        </div>
        <p className="text-sm font-medium text-[var(--text-primary)]">
          Password updated and all previous sessions revoked.
        </p>
        <Link href="/login" className="block">
          <Button className="w-full" size="lg">Sign in with new password</Button>
        </Link>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {error && (
        <div className="rounded-[8px] border border-red-500/20 bg-red-500/10 p-3 text-xs font-medium text-[var(--negative)]">
          {error}
        </div>
      )}

      {step === "request" ? (
        <form onSubmit={handleRequest} className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">Account email</label>
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              className={inputClassName}
            />
          </div>
          <Button type="submit" disabled={loading} className="w-full" size="lg">
            {loading ? "Sending..." : "Send reset link"}
          </Button>
        </form>
      ) : (
        <form onSubmit={handleConfirm} className="space-y-4">
          <div>
            <label className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">Reset token</label>
            <input
              type="text"
              required
              value={token}
              onChange={(e) => setToken(e.target.value)}
              placeholder="Paste token from email"
              className={inputClassName}
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">New password</label>
            <input
              type="password"
              required
              minLength={8}
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              placeholder="••••••••"
              className={inputClassName}
            />
          </div>
          <Button type="submit" disabled={loading} className="w-full" size="lg">
            {loading ? "Updating..." : "Reset password"}
          </Button>
        </form>
      )}
    </div>
  );
}

export default function ForgotPasswordPage() {
  return (
    <AuthShell title="Reset your password" subtitle="Request a 30-minute single-use password reset token.">
      <Suspense fallback={<p className="text-sm text-[var(--text-muted)]">Loading...</p>}>
        <ForgotPasswordInner />
      </Suspense>
    </AuthShell>
  );
}
