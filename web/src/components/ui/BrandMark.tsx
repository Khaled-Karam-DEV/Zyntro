import React from "react";
import Link from "next/link";

interface BrandMarkProps {
  label: string;
  href?: string;
}

export function BrandMark({ label, href = "/" }: BrandMarkProps) {
  return (
    <Link href={href} className="flex items-center gap-2.5 shrink-0">
      <span
        aria-hidden="true"
        className="flex h-8 w-8 items-center justify-center rounded-[8px] bg-[#1d4ed8] text-white dark:bg-[#eef0f5] dark:text-[#0f1116]"
      >
        <svg width="14" height="14" viewBox="0 0 14 14" fill="none">
          <path
            d="M2.5 3H11.5L4.5 11H11.5"
            stroke="currentColor"
            strokeWidth="1.75"
            strokeLinecap="square"
            strokeLinejoin="miter"
          />
        </svg>
      </span>
      <span className="text-base font-semibold tracking-[-0.02em] text-[var(--text-primary)]">
        {label}
      </span>
    </Link>
  );
}
