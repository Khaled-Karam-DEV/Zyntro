import React from "react";

interface BadgeProps {
  variant?: "accent" | "neutral" | "positive" | "negative";
  children: React.ReactNode;
  className?: string;
}

const styles: Record<NonNullable<BadgeProps["variant"]>, string> = {
  accent: "rounded-full bg-[var(--accent-soft)] px-2.5 py-0.5 text-[var(--accent)]",
  neutral: "rounded-full bg-[var(--bg-raised)] px-2.5 py-0.5 text-[var(--text-secondary)]",
  positive: "rounded-full bg-[#eaf6e9] dark:bg-[rgba(76,195,138,0.14)] px-2.5 py-0.5 text-[var(--positive)]",
  negative: "rounded-full bg-[#fee] dark:bg-[rgba(225,75,83,0.14)] px-2.5 py-0.5 text-[var(--negative)]",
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
