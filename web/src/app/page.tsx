import { Navbar } from "@/components/layout/Navbar";
import { HeroSection } from "@/components/home/HeroSection";
import { TrustStrip } from "@/components/home/TrustStrip";
import { CategoryGrid } from "@/components/home/CategoryGrid";
import { FlashDealsSection } from "@/components/home/FlashDealsSection";
import { TrendingSection } from "@/components/home/TrendingSection";
import { Footer } from "@/components/layout/Footer";

export default function HomePage() {
  return (
    <div className="min-h-screen flex flex-col">
      <Navbar />
      <main className="flex-1">
        <HeroSection />
        <TrustStrip />
        <CategoryGrid />
        <FlashDealsSection />
        <TrendingSection />
      </main>
      <Footer />
    </div>
  );
}
