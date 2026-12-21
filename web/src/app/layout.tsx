import type { Metadata } from "next";
import { Archivo, DM_Sans, Noto_Sans_Arabic } from "next/font/google";
import "./globals.css";
import { AppProvider } from "@/context/AppContext";
import { CompareProvider } from "@/context/CompareContext";
import { DeliveryProvider } from "@/context/DeliveryContext";
import { CartProvider } from "@/context/CartContext";
import { WishlistProvider } from "@/context/WishlistContext";
import { CompareTray } from "@/components/compare/CompareTray";
import { LocationPickerModal } from "@/components/delivery/LocationPickerModal";
import { ToastBanner } from "@/components/ui/ToastBanner";

const dmSans = DM_Sans({
  subsets: ["latin"],
  weight: ["400", "500", "600", "700"],
  variable: "--font-sans",
});

const archivo = Archivo({
  subsets: ["latin"],
  weight: ["700", "800", "900"],
  variable: "--font-display",
});

const notoSansArabic = Noto_Sans_Arabic({
  subsets: ["arabic"],
  variable: "--font-arabic",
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
