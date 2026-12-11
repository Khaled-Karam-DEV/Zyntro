import React from "react";

interface BadgeProps {
  variant?: "accent" | "neutral" | "positive" | "negative";
  children: React.ReactNode;
  className?: string;
}

const styles: Record<NonNullable<BadgeProps["variant"]>, string> = {
  accent: "bg-[var(--accent-soft)] text-[var(--accent)]",
  neutral: "bg-[var(--bg-raised)] text-[var(--text-secondary)] border border-[var(--border-hairline)]",
  positive: "bg-emerald-500/10 text-[var(--positive)]",
  negative: "bg-red-500/10 text-[var(--negative)]",
};

export function Badge({ variant = "neutral", children, className = "" }: BadgeProps) {
  return (
    <span
      className={`font-mono-tabular inline-flex items-center rounded-[6px] px-2 py-0.5 text-xs font-medium ${styles[variant]} ${className}`}
    >
      {children}
    </span>
  );
}
