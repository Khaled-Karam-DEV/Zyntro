import type { Metadata } from "next";
import localFont from "next/font/local";
import "./globals.css";
import { AppProvider } from "@/context/AppContext";
import { CompareProvider } from "@/context/CompareContext";
import { DeliveryProvider } from "@/context/DeliveryContext";
import { CartProvider } from "@/context/CartContext";
import { WishlistProvider } from "@/context/WishlistContext";
import { CompareTray } from "@/components/compare/CompareTray";
import { LocationPickerModal } from "@/components/delivery/LocationPickerModal";
import { PreviewNotice } from "@/components/layout/PreviewNotice";
import { ToastBanner } from "@/components/ui/ToastBanner";

const dmSans = localFont({
  src: "./fonts/dm-sans-latin.woff2",
  weight: "400 700",
  variable: "--font-sans",
  display: "swap",
});

const archivo = localFont({
  src: "./fonts/archivo-latin.woff2",
  weight: "700 900",
  variable: "--font-display",
  display: "swap",
});

const notoSansArabic = localFont({
  src: "./fonts/noto-sans-arabic.woff2",
  weight: "100 900",
  variable: "--font-arabic",
  display: "swap",
});

const siteUrl = process.env.NEXT_PUBLIC_SITE_URL ?? "http://localhost:3000";

export const metadata: Metadata = {
  metadataBase: new URL(siteUrl),
  title: {
    default: "Zyntro — Electronics and home appliances",
    template: "%s | Zyntro",
  },
  description:
    "Consumer electronics, 4K OLED TVs, laptops, and home appliances in Egypt with 0% installments and official warranty.",
  openGraph: {
    type: "website",
    siteName: "Zyntro",
    title: "Zyntro — Electronics and home appliances",
    description:
      "Shop flagship smartphones, laptops, OLED TVs, and appliances across Egypt with same-day delivery and official warranty.",
    locale: "en_EG",
  },
  twitter: {
    card: "summary_large_image",
    title: "Zyntro — Electronics and home appliances",
    description:
      "Shop flagship smartphones, laptops, OLED TVs, and appliances across Egypt with official warranty.",
  },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html
      lang="en"
      suppressHydrationWarning
      className={`${dmSans.variable} ${archivo.variable} ${notoSansArabic.variable}`}
    >
      <body className="antialiased">
        <AppProvider>
          <DeliveryProvider>
            <CartProvider>
              <WishlistProvider>
                <CompareProvider>
                  <PreviewNotice />
                  {children}
                  <CompareTray />
                  <LocationPickerModal />
                  <ToastBanner />
                </CompareProvider>
              </WishlistProvider>
            </CartProvider>
          </DeliveryProvider>
        </AppProvider>
      </body>
    </html>
  );
}
