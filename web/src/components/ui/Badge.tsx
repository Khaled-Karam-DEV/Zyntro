import React from "react";

interface BadgeProps {
  variant?: "accent" | "neutral" | "positive" | "negative";
  children: React.ReactNode;
  className?: string;
}

const styles: Record<NonNullable<BadgeProps["variant"]>, string> = {
  accent: "text-[var(--accent)]",
  neutral: "text-[var(--text-secondary)]",
  positive: "text-[var(--positive)]",
  negative: "text-[var(--negative)]",
};

export function Badge({ variant = "neutral", children, className = "" }: BadgeProps) {
  return (
    <span
      className={`inline-flex items-center text-xs font-medium ${styles[variant]} ${className}`}
    >
      {children}
    </span>
  );
}
