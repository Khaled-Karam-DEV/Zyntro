import type { Metadata } from "next";
import { Inter, IBM_Plex_Mono, IBM_Plex_Sans_Arabic } from "next/font/google";
import "./globals.css";
import { AppProvider } from "@/context/AppContext";
import { ToastBanner } from "@/components/ui/ToastBanner";

const inter = Inter({
  subsets: ["latin"],
  variable: "--font-sans",
  weight: ["400", "500", "600"],
});

const ibmPlexMono = IBM_Plex_Mono({
  subsets: ["latin"],
  variable: "--font-mono",
  weight: ["400", "500"],
});

const ibmPlexArabic = IBM_Plex_Sans_Arabic({
  subsets: ["arabic"],
  variable: "--font-arabic",
  weight: ["400", "500", "600"],
});

export const metadata: Metadata = {
  title: "Zyntro — Electronics and home appliances",
  description:
    "Consumer electronics, 4K OLED TVs, laptops, and home appliances in Egypt with 0% installments and official warranty.",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html
      lang="en"
      suppressHydrationWarning
      className={`${inter.variable} ${ibmPlexMono.variable} ${ibmPlexArabic.variable}`}
    >
      <body className="antialiased">
        <AppProvider>
          {children}
          <ToastBanner />
        </AppProvider>
      </body>
    </html>
  );
}
