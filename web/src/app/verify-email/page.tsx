"use client";

import React, { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { CheckCircle2, AlertCircle, Loader2 } from "lucide-react";
import { AuthShell } from "@/components/auth/AuthShell";
import { Button } from "@/components/ui/Button";
import { extractErrorMessage, zyntroApi } from "@/lib/api";

function VerifyEmailInner() {
  const params = useSearchParams();
  const token = params.get("token");

  const [status, setStatus] = useState<"loading" | "success" | "error">(token ? "loading" : "error");
  const [message, setMessage] = useState<string>(
    token ? "Verifying your email link..." : "Missing verification token in URL."
  );

  useEffect(() => {
    if (!token) return;
    window.history.replaceState(null, "", window.location.pathname);
    zyntroApi
      .verifyEmail(token)
      .then(() => {
        setStatus("success");
        setMessage("Your email address is verified. You can now sign in.");
      })
      .catch((err) => {
        setStatus("error");
        setMessage(extractErrorMessage(err, "Verification link is invalid or expired."));
      });
  }, [token]);

  return (
    <div className="space-y-4 text-center py-4">
      {status === "loading" && (
        <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-[10px] border border-[var(--border-hairline)] bg-[var(--bg-raised)]">
          <Loader2 className="h-4 w-4 animate-spin text-[var(--text-muted)]" strokeWidth={1.5} />
        </div>
      )}
      {status === "success" && (
        <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-[10px] bg-emerald-500/10 text-[var(--positive)]">
          <CheckCircle2 className="h-4 w-4 text-[var(--positive)]" strokeWidth={1.5} />
        </div>
      )}
      {status === "error" && (
        <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-[10px] bg-red-500/10 text-[var(--negative)]">
          <AlertCircle className="h-4 w-4 text-[var(--negative)]" strokeWidth={1.5} />
        </div>
      )}
      <p className="text-sm font-medium text-[var(--text-primary)]">{message}</p>
      <Link href="/login" className="block pt-2">
        <Button className="w-full" size="lg">Continue to sign in</Button>
      </Link>
    </div>
  );
}

export default function VerifyEmailPage() {
  return (
    <AuthShell title="Email verification" subtitle="Confirming your Zyntro account activation link.">
      <Suspense fallback={<p className="text-sm text-[var(--text-muted)]">Loading...</p>}>
        <VerifyEmailInner />
      </Suspense>
    </AuthShell>
  );
}
