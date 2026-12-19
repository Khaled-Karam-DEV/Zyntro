import type { Metadata } from "next";
import { Noto_Sans, Noto_Sans_Arabic } from "next/font/google";
import "./globals.css";
import { AppProvider } from "@/context/AppContext";
import { CompareProvider } from "@/context/CompareContext";
import { DeliveryProvider } from "@/context/DeliveryContext";
import { CartProvider } from "@/context/CartContext";
import { WishlistProvider } from "@/context/WishlistContext";
import { CompareTray } from "@/components/compare/CompareTray";
import { LocationPickerModal } from "@/components/delivery/LocationPickerModal";
import { ToastBanner } from "@/components/ui/ToastBanner";

const notoSans = Noto_Sans({
  subsets: ["latin"],
  variable: "--font-sans",
});

const notoSansArabic = Noto_Sans_Arabic({
  subsets: ["arabic"],
  variable: "--font-arabic",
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
      className={`${notoSans.variable} ${notoSansArabic.variable}`}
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
