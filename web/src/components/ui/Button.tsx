import React from "react";

interface ButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: "primary" | "secondary" | "outline" | "ghost";
  size?: "sm" | "md" | "lg" | "xl";
}

const variantClasses: Record<NonNullable<ButtonProps["variant"]>, string> = {
  primary:
    "bg-[#1d4ed8] hover:bg-[#1e40af] text-white dark:bg-[#eef0f5] dark:hover:bg-[#ffffff] dark:text-[#0f1116] active:scale-[0.98]",
  secondary:
    "bg-[var(--bg-raised)] hover:opacity-85 text-[var(--text-primary)] active:scale-[0.98]",
  outline:
    "bg-[var(--bg-raised)] hover:opacity-85 text-[var(--text-primary)] active:scale-[0.98]",
  ghost:
    "bg-transparent hover:bg-[var(--bg-raised)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]",
};

const sizeClasses: Record<NonNullable<ButtonProps["size"]>, string> = {
  sm: "h-8 px-3 text-[13px] font-medium",
  md: "h-9 px-4 text-sm font-medium",
  lg: "h-11 px-5 text-sm font-medium",
  xl: "h-13 px-6 text-[15px] font-semibold",
};

export function Button({
  variant = "primary",
  size = "md",
  className = "",
  children,
  ...props
}: ButtonProps) {
  const radiusClass = /\brounded-/.test(className) ? "" : "rounded-[8px]";

  return (
    <button
      className={`inline-flex items-center justify-center gap-2 ${radiusClass} transition-[color,background-color,opacity,transform] duration-150 ease-[cubic-bezier(0.22,1,0.36,1)] cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed ${variantClasses[variant]} ${sizeClasses[size]} ${className}`}
      {...props}
    >
      {children}
    </button>
  );
}
