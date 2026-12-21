import React from "react";

interface ButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: "primary" | "secondary" | "outline" | "ghost";
  size?: "sm" | "md" | "lg" | "xl";
}

const variantClasses: Record<NonNullable<ButtonProps["variant"]>, string> = {
  primary:
    "bg-[var(--accent)] hover:bg-[var(--accent-hover)] active:bg-[var(--accent-pressed)] text-white active:scale-[0.98]",
  secondary:
    "bg-[var(--accent-soft)] hover:bg-[#ffe9df] dark:hover:bg-[rgba(255,83,28,0.22)] text-[var(--text-primary)] active:scale-[0.98]",
  outline:
    "border border-[var(--border-strong)] bg-transparent hover:border-[var(--text-primary)] text-[var(--text-primary)] active:scale-[0.98]",
  ghost:
    "bg-transparent text-[var(--accent)] hover:text-[var(--accent-hover)] active:text-[var(--accent-pressed)]",
};

const sizeClasses: Record<NonNullable<ButtonProps["size"]>, string> = {
  sm: "h-8 px-3.5 text-xs font-medium",
  md: "h-10 px-5 text-sm font-medium",
  lg: "h-12 px-6 text-sm font-semibold",
  xl: "h-14 px-8 text-base font-semibold",
};

export function Button({
  variant = "primary",
  size = "md",
  className = "",
  children,
  ...props
}: ButtonProps) {
  const radiusClass = /\brounded-/.test(className) ? "" : "rounded-full";

  return (
    <button
      className={`inline-flex items-center justify-center gap-2 ${radiusClass} transition-[color,background-color,opacity,transform] duration-150 ease-[cubic-bezier(0.22,1,0.36,1)] cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed ${variantClasses[variant]} ${sizeClasses[size]} ${className}`}
      {...props}
    >
      {children}
    </button>
  );
}
