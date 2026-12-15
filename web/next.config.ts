import type { NextConfig } from "next";

function extractOrigin(rawUrl: string | undefined, fallback: string): string {
  try {
    return new URL(rawUrl ?? fallback).origin;
  } catch {
    return fallback;
  }
}

const isDev = process.env.NODE_ENV !== "production";
const apiOrigin = extractOrigin(process.env.NEXT_PUBLIC_API_URL, "http://localhost:8080");
const mediaOrigin = extractOrigin(process.env.NEXT_PUBLIC_MEDIA_URL, "http://localhost:9000");

const cspHeader = [
  "default-src 'self'",
  `script-src 'self' 'unsafe-inline'${isDev ? " 'unsafe-eval'" : ""}`,
  "style-src 'self' 'unsafe-inline'",
  `img-src 'self' data: blob: ${mediaOrigin}`,
  "font-src 'self' data:",
  `connect-src 'self' ${apiOrigin} ${mediaOrigin}`,
  "frame-ancestors 'none'",
  "base-uri 'self'",
  "form-action 'self'",
].join("; ");

const nextConfig: NextConfig = {
  images: {
    unoptimized: true,
  },
  async headers() {
    const securityHeaders = [
      { key: "Content-Security-Policy", value: cspHeader },
      { key: "X-Frame-Options", value: "DENY" },
      { key: "X-Content-Type-Options", value: "nosniff" },
      { key: "Referrer-Policy", value: "no-referrer" },
      { key: "Permissions-Policy", value: "camera=(), microphone=(), geolocation=()" },
    ];
    if (!isDev) {
      securityHeaders.push({
        key: "Strict-Transport-Security",
        value: "max-age=31536000; includeSubDomains",
      });
    }
    return [
      {
        source: "/(.*)",
        headers: securityHeaders,
      },
    ];
  },
};

export default nextConfig;
