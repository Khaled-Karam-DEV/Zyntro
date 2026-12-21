"use client";

import React from "react";
import { Locale } from "@/lib/i18n";

/** Standalone side-by-side payment and installment logos for the storefront footer. */
export function PaymentLogos({ locale, inverted = false }: { locale: Locale; inverted?: boolean }) {
  const isAr = locale === "ar";
  const codLabel = isAr ? "الدفع عند الاستلام" : "Cash on Delivery";
  const valuLabel = isAr ? "تقسيط valU 0%" : "valU 0% Installments";
  const visaClass = inverted ? "fill-white" : "fill-[#1A1F71] dark:fill-white";
  const meezaClass = inverted ? "fill-[#D8B4FE]" : "fill-[#5B2D90] dark:fill-[#C084FC]";
  const meezaTextClass = inverted ? "fill-white" : "fill-[#5B2D90] dark:fill-[#E9D5FF]";
  const valuTextClass = inverted ? "fill-white" : "fill-[#0F172A] dark:fill-white";

  return (
    <div
      className={`${inverted ? "" : "mt-3"} flex flex-wrap lg:flex-nowrap items-center gap-3`}
      role="list"
      aria-label={isAr ? "طرق الدفع والتقسيط" : "Payment and installment methods"}
    >
      {/* Visa */}
      <span role="listitem" title="Visa" className="inline-flex shrink-0 items-center">
        <svg
          viewBox="0 0 64 22"
          className="h-[18px] w-auto"
          role="img"
          aria-label="Visa"
        >
          <path
            d="M25.9 2.2l-3.9 17.6h4.7L30.6 2.2h-4.7zm19.3 11.4l2.5-6.8 1.4 6.8h-3.9zm5.2 6.2h4.3L51 2.2h-3.9c-.9 0-1.6.5-1.9 1.3L38.3 19.8h4.9l1-2.7h6l.2 2.7zm-12-5.7c0-4.6-6.4-4.9-6.4-7 0-.6.6-1.3 1.9-1.5.7-.1 2.4-.1 4.4.8l.8-3.7c-1.1-.4-2.5-.8-4.2-.8-4.4 0-7.6 2.4-7.6 5.8 0 2.5 2.2 3.9 4 4.8 1.8.9 2.4 1.4 2.4 2.2 0 1.2-1.4 1.7-2.7 1.7-2.3 0-3.6-.6-4.7-1.1l-.8 3.9c1.1.5 3.1.9 5.1.9 4.8 0 7.9-2.3 7.8-6zm-23-11.9l-7.5 17.6H12L8.4 5.7c-.2-.9-.4-1.2-1.1-1.6C6.2 3.5 4.3 2.9 2.7 2.6l.1-.4h7.9c1 0 1.9.7 2.1 1.8l1.9 10.2L19.6 2.2h4.8z"
            className={visaClass}
          />
          <polygon points="2.8,2.2 10.7,2.2 12.1,7.3 8.1,4.4" fill="#F7B600" />
        </svg>
      </span>

      {/* Mastercard */}
      <span role="listitem" title="Mastercard" className="inline-flex shrink-0 items-center">
        <svg
          viewBox="0 0 40 24"
          className="h-5 w-auto"
          role="img"
          aria-label="Mastercard"
        >
          <circle cx="14.5" cy="12" r="9.5" fill="#EB001B" />
          <circle cx="25.5" cy="12" r="9.5" fill="#F79E1B" />
          <path
            d="M20 4.3a9.5 9.5 0 0 0 0 15.4 9.5 9.5 0 0 0 0-15.4z"
            fill="#FF5F00"
          />
        </svg>
      </span>

      {/* Meeza */}
      <span role="listitem" title="Meeza" className="inline-flex shrink-0 items-center">
        <svg
          viewBox="0 0 68 24"
          className="h-5 w-auto"
          role="img"
          aria-label="Meeza"
        >
          <path
            d="M4 17.5C6.2 9.5 11.2 4.5 16.5 4.5c2.2 0 3.7 1.4 4.1 3.7 1.5-2.3 3.5-3.7 5.7-3.7 3 0 4.8 2.3 4.3 6.2l-1.1 6.8h-4.1l1-6c.3-1.8-.3-2.9-1.6-2.9-1.5 0-2.8 1.5-3.4 4.2l-.9 4.7h-4.1l1-6c.3-1.8-.3-2.9-1.6-2.9-1.6 0-2.9 1.6-3.5 4.3l-.9 4.6H4z"
            className={meezaClass}
          />
          <path
            d="M5.5 19.5c8.5-2.6 17.5-2.8 25.5-.6"
            stroke="#00A88F"
            strokeWidth="2.2"
            strokeLinecap="round"
            fill="none"
          />
          <text
            x="34"
            y="16.5"
            fontSize="9.5"
            fontWeight="700"
            fontFamily="system-ui, -apple-system, sans-serif"
            letterSpacing="-0.3"
            className={meezaTextClass}
          >
            meeza
          </text>
        </svg>
      </span>

      {/* valU 0% */}
      <span role="listitem" title={valuLabel} className="inline-flex shrink-0 items-center">
        <svg
          viewBox="0 0 60 24"
          className="h-5 w-auto"
          role="img"
          aria-label={valuLabel}
        >
          <text
            x="2"
            y="15.5"
            fontSize="13.5"
            fontWeight="800"
            fontFamily="system-ui, -apple-system, sans-serif"
            letterSpacing="-0.4"
            className={valuTextClass}
          >
            val
            <tspan fill="#00B2A9">U</tspan>
          </text>
          <path
            d="M4 19.5c9.5 3 21 3 30.5-.2"
            stroke="#00B2A9"
            strokeWidth="2"
            strokeLinecap="round"
            fill="none"
          />
          <text
            x="40"
            y="15"
            fontSize="9"
            fontWeight="700"
            fontFamily="system-ui, -apple-system, sans-serif"
            className="fill-[#00B2A9]"
          >
            0%
          </text>
        </svg>
      </span>

      {/* Cash on Delivery */}
      <span role="listitem" title={codLabel} className="inline-flex shrink-0 items-center">
        <svg
          viewBox="0 0 40 24"
          className="h-5 w-auto"
          role="img"
          aria-label={codLabel}
        >
          <rect x="2" y="5" width="26" height="15" rx="2.5" fill="#16A34A" />
          <rect x="5" y="7.5" width="20" height="10" rx="1.5" fill="#22C55E" />
          <circle cx="15" cy="12.5" r="3.4" fill="#DCFCE7" />
          <path
            d="M15 10.6v3.8M13.8 11.7c0-.5.5-.8 1.2-.8.7 0 1.2.3 1.2.8 0 .6-.7.8-1.2 1-.6.2-1.2.4-1.2 1 0 .5.5.8 1.2.8.7 0 1.2-.3 1.2-.8"
            stroke="#15803D"
            strokeWidth="1"
            strokeLinecap="round"
            fill="none"
          />
          <circle cx="30" cy="15.5" r="6" fill="#F59E0B" />
          <circle cx="30" cy="15.5" r="4.2" fill="#FBBF24" />
          <path
            d="M28.3 15.5l1.2 1.2 2.4-2.5"
            stroke="#78350F"
            strokeWidth="1.4"
            strokeLinecap="round"
            strokeLinejoin="round"
            fill="none"
          />
        </svg>
      </span>
    </div>
  );
}
