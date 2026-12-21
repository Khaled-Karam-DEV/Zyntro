import { Navbar } from "@/components/layout/Navbar";
import { HeroSection } from "@/components/home/HeroSection";
import { BrandShopSection } from "@/components/home/BrandShopSection";
import { FlashDealsSection } from "@/components/home/FlashDealsSection";
import { TrustStrip } from "@/components/home/TrustStrip";
import { CategoryGrid } from "@/components/home/CategoryGrid";
import { TrendingSection } from "@/components/home/TrendingSection";
import { Footer } from "@/components/layout/Footer";

export default function HomePage() {
  return (
    <div className="min-h-screen flex flex-col">
      <Navbar />
      <main className="flex-1">
        <HeroSection />
        <BrandShopSection />
        <FlashDealsSection />
        <TrustStrip />
        <CategoryGrid />
        <TrendingSection />
      </main>
      <Footer />
    </div>
  );
}
