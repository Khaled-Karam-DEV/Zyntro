import { NextResponse } from "next/server";

export const dynamic = "force-dynamic";

export function GET() {
  const teamId = process.env.APPLE_TEAM_ID?.trim() || "";
  const bundleId = process.env.APPLE_BUNDLE_ID?.trim() || "com.zyntro.zyntroMobile";
  const appId = teamId ? `${teamId}.${bundleId}` : bundleId;

  const payload = {
    applinks: {
      apps: [],
      details: teamId
        ? [
            {
              appID: appId,
              paths: ["/products/*", "/categories", "/search", "/orders/*"],
            },
          ]
        : [],
    },
  };

  return NextResponse.json(payload, {
    headers: {
      "Content-Type": "application/json",
      "Cache-Control": "public, max-age=3600",
    },
  });
}
