"use client";

import React, { useState } from "react";
import Link from "next/link";
import { ArrowRight, CheckCircle2 } from "lucide-react";
import { AuthShell, inputClassName } from "@/components/auth/AuthShell";
import { Button } from "@/components/ui/Button";
import { extractErrorMessage, zyntroApi } from "@/lib/api";

export default function RegisterPage() {
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [phone, setPhone] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [registeredEmail, setRegisteredEmail] = useState<string | null>(null);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      await zyntroApi.register({
        fullName,
        email,
        phone: phone.trim() ? phone : undefined,
        password,
      });
      setRegisteredEmail(email);
    } catch (err) {
      setError(extractErrorMessage(err, "Registration failed."));
    } finally {
      setLoading(false);
    }
  }

  return (
    <AuthShell
      title="Create a Zyntro account"
      subtitle="Access 0% installments, order tracking, and saved addresses."
    >
      {registeredEmail ? (
        <div className="space-y-4 text-center py-2">
          <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-[10px] bg-emerald-500/10 text-[var(--positive)]">
            <CheckCircle2 className="h-4 w-4 text-[var(--positive)]" strokeWidth={1.5} />
          </div>
          <h2 className="text-base font-medium text-[var(--text-primary)]">Check your inbox</h2>
          <p className="text-sm text-[var(--text-secondary)]">
            We sent a 30-minute confirmation link to{" "}
            <span className="font-medium text-[var(--text-primary)]">{registeredEmail}</span>
            {process.env.NODE_ENV === "development" ? " (Mailpit in local dev)." : "."}
          </p>
          <Link href="/login" className="block pt-2">
            <Button className="w-full" size="lg">Go to sign in</Button>
          </Link>
        </div>
      ) : (
        <form onSubmit={handleSubmit} className="space-y-4">
          {error && (
            <div className="rounded-[8px] border border-red-500/20 bg-red-500/10 p-3 text-xs font-medium text-[var(--negative)]">
              {error}
            </div>
          )}

          <div>
            <label className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">Full name</label>
            <input
              type="text"
              required
              minLength={2}
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              placeholder="Ahmed Hassan"
              className={inputClassName}
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">Email address</label>
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="ahmed@example.com"
              className={inputClassName}
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">
              Phone number (optional, Egypt 010... or +20...)
            </label>
            <input
              type="tel"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="0101 234 5678"
              className={inputClassName}
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-[var(--text-secondary)] mb-1.5">Password (8+ characters)</label>
            <input
              type="password"
              required
              minLength={8}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••"
              className={inputClassName}
            />
          </div>

          <Button type="submit" disabled={loading} className="w-full" size="lg">
            <span>{loading ? "Creating account..." : "Create an account"}</span>
            <ArrowRight className="h-4 w-4" strokeWidth={1.5} />
          </Button>

          <p className="text-center text-xs text-[var(--text-secondary)] pt-2">
            Already have an account?{" "}
            <Link href="/login" className="font-medium text-[var(--accent)] hover:underline">
              Sign in
            </Link>
          </p>
        </form>
      )}
    </AuthShell>
  );
}
