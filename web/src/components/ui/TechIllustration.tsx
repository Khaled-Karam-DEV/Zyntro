import React from "react";
import { IllustrationKind } from "@/data/catalog";

interface Props {
  kind: IllustrationKind;
  className?: string;
}

export function TechIllustration({ kind, className = "w-full h-full" }: Props) {
  switch (kind) {
    case "smartphone":
      return (
        <svg viewBox="0 0 160 140" fill="none" className={className} aria-hidden="true">
          <rect x="48" y="12" width="64" height="116" rx="14" fill="#1E293B" stroke="#334155" strokeWidth="2" />
          <rect x="53" y="18" width="54" height="104" rx="10" fill="#0F172A" />
          <rect x="70" y="22" width="20" height="3.5" rx="1.75" fill="#334155" />
          <rect x="61" y="92" width="38" height="4" rx="2" fill="#475569" />
          <rect x="67" y="100" width="26" height="3" rx="1.5" fill="#334155" />
        </svg>
      );

    case "laptop":
      return (
        <svg viewBox="0 0 160 140" fill="none" className={className} aria-hidden="true">
          <rect x="26" y="24" width="108" height="72" rx="8" fill="#1E293B" stroke="#334155" strokeWidth="2" />
          <rect x="32" y="30" width="96" height="60" rx="4" fill="#0F172A" />
          <rect x="14" y="98" width="132" height="10" rx="5" fill="#94A3B8" />
          <rect x="64" y="101" width="32" height="3" rx="1.5" fill="#64748B" />
        </svg>
      );

    case "tv":
      return (
        <svg viewBox="0 0 160 140" fill="none" className={className} aria-hidden="true">
          <rect x="16" y="22" width="128" height="78" rx="6" fill="#0F172A" stroke="#334155" strokeWidth="2" />
          <rect x="21" y="27" width="118" height="68" rx="3" fill="#1E293B" />
          <rect x="75" y="100" width="10" height="12" fill="#475569" />
          <rect x="52" y="112" width="56" height="5" rx="2.5" fill="#64748B" />
        </svg>
      );

    case "appliance":
      return (
        <svg viewBox="0 0 160 140" fill="none" className={className} aria-hidden="true">
          <rect x="46" y="16" width="68" height="108" rx="10" fill="#CBD5E1" stroke="#94A3B8" strokeWidth="2" />
          <rect x="50" y="20" width="60" height="58" rx="6" fill="#F8FAFC" />
          <rect x="50" y="82" width="60" height="38" rx="6" fill="#F1F5F9" />
          <rect x="58" y="34" width="14" height="20" rx="3" fill="#1E293B" />
          <rect x="98" y="40" width="3.5" height="22" rx="1.75" fill="#64748B" />
          <rect x="98" y="90" width="3.5" height="16" rx="1.75" fill="#64748B" />
        </svg>
      );

    case "audio":
      return (
        <svg viewBox="0 0 160 140" fill="none" className={className} aria-hidden="true">
          <rect x="36" y="30" width="88" height="80" rx="22" fill="#F8FAFC" stroke="#94A3B8" strokeWidth="2" />
          <line x1="38" y1="60" x2="122" y2="60" stroke="#CBD5E1" strokeWidth="2" />
          <rect x="54" y="45" width="20" height="32" rx="10" fill="#1E293B" />
          <rect x="86" y="45" width="20" height="32" rx="10" fill="#1E293B" />
          <circle cx="80" cy="88" r="3" fill="#64748B" />
        </svg>
      );

    case "gaming":
      return (
        <svg viewBox="0 0 160 140" fill="none" className={className} aria-hidden="true">
          <rect x="28" y="42" width="104" height="56" rx="22" fill="#1E293B" stroke="#334155" strokeWidth="2" />
          <circle cx="56" cy="70" r="10" fill="#0F172A" stroke="#475569" strokeWidth="2" />
          <circle cx="104" cy="70" r="10" fill="#0F172A" stroke="#475569" strokeWidth="2" />
          <rect x="72" y="65" width="16" height="6" rx="3" fill="#475569" />
        </svg>
      );

    case "smartwatch":
      return (
        <svg viewBox="0 0 160 140" fill="none" className={className} aria-hidden="true">
          <rect x="65" y="12" width="30" height="116" rx="10" fill="#334155" />
          <rect x="48" y="36" width="64" height="68" rx="16" fill="#0F172A" stroke="#475569" strokeWidth="2" />
          <circle cx="80" cy="70" r="18" stroke="#64748B" strokeWidth="2.5" />
          <path d="M80 60V71L88 75" stroke="#E2E8F0" strokeWidth="2" strokeLinecap="round" />
        </svg>
      );

    case "speaker":
      return (
        <svg viewBox="0 0 160 140" fill="none" className={className} aria-hidden="true">
          <rect x="48" y="20" width="64" height="100" rx="16" fill="#1E293B" stroke="#334155" strokeWidth="2" />
          <circle cx="80" cy="52" r="12" fill="#0F172A" stroke="#475569" strokeWidth="2" />
          <circle cx="80" cy="90" r="18" fill="#0F172A" stroke="#475569" strokeWidth="2" />
          <circle cx="80" cy="90" r="6" fill="#334155" />
        </svg>
      );
  }
}
