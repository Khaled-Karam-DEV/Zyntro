"use client";

import React from "react";
import { useApp } from "@/context/AppContext";
import { IS_DEMO_MODE } from "@/lib/api";

/** Tells visitors of the public demo that nothing here can really be bought. */
export function PreviewNotice() {
  const { t } = useApp();
  if (!IS_DEMO_MODE) return null;

  return (
    <aside
      aria-label={t.previewNoticeTitle}
      className="bg-[#100400] px-4 py-2.5 text-center text-sm leading-snug text-[#cbc6c4] dark:bg-[var(--bg-raised)]"
    >
      <strong className="font-semibold text-white">{t.previewNoticeTitle}</strong>{" "}
      <span>{t.previewNoticeBody}</span>
    </aside>
  );
}
