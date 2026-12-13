package com.zyntro.api.storefront.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.storefront.cache.StorefrontCacheService;
import com.zyntro.api.storefront.config.StorefrontCacheProperties;
import com.zyntro.api.storefront.domain.FlashDeal;
import com.zyntro.api.storefront.domain.HeroBanner;
import com.zyntro.api.storefront.dto.FlashDealDto;
import com.zyntro.api.storefront.dto.HeroBannerRequest;
import com.zyntro.api.storefront.dto.HomepageResponse;
import com.zyntro.api.storefront.repository.FlashDealRepository;
import com.zyntro.api.storefront.repository.HeroBannerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HomepageServiceTest {

    @Mock
    private HeroBannerRepository bannerRepository;
    @Mock
    private FlashDealRepository dealRepository;
    @Mock
    private MegaMenuService megaMenuService;
    @Mock
    private StorefrontCacheService cacheService;

    private HomepageService service;

    @BeforeEach
    void setUp() {
        service = new HomepageService(
                bannerRepository,
                dealRepository,
                megaMenuService,
                cacheService,
                new StorefrontCacheProperties(300, 900, 5, 15)
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void getHomepageFallsBackToDefaultBannerAndFiltersExpiredCachedDeals() {
        HeroBanner expiredBanner = new HeroBanner();
        expiredBanner.setId(UUID.randomUUID());
        expiredBanner.setTitleEn("Expired");
        expiredBanner.setTitleAr("منتهي");
        expiredBanner.setSubtitleEn("Sub");
        expiredBanner.setSubtitleAr("فرعي");
        expiredBanner.setImageUrl("/img.jpg");
        expiredBanner.setCtaLabelEn("Go");
        expiredBanner.setCtaLabelAr("اذهب");
        expiredBanner.setCtaLink("/categories");
        expiredBanner.setEndsAt(Instant.now().minusSeconds(60));
        expiredBanner.setDefaultBanner(false);
        expiredBanner.setActive(true);

        HeroBanner fallbackBanner = new HeroBanner();
        fallbackBanner.setId(UUID.randomUUID());
        fallbackBanner.setTitleEn("Default Hero");
        fallbackBanner.setTitleAr("افتراضي");
        fallbackBanner.setSubtitleEn("Sub");
        fallbackBanner.setSubtitleAr("فرعي");
        fallbackBanner.setImageUrl("/images/hero-hardware.jpg");
        fallbackBanner.setCtaLabelEn("Shop");
        fallbackBanner.setCtaLabelAr("تسوق");
        fallbackBanner.setCtaLink("/categories");
        fallbackBanner.setDefaultBanner(true);
        fallbackBanner.setActive(true);

        FlashDeal activeDeal = new FlashDeal();
        activeDeal.setId(UUID.randomUUID());
        activeDeal.setCategorySlug("tvs");
        activeDeal.setTitleEn("LG OLED");
        activeDeal.setTitleAr("شاشة");
        activeDeal.setBrand("LG");
        activeDeal.setSpecSummary("120Hz");
        activeDeal.setIconKey("tv");
        activeDeal.setOriginalPrice(BigDecimal.valueOf(80000));
        activeDeal.setDealPrice(BigDecimal.valueOf(64000));
        activeDeal.setMonthlyInstallment(BigDecimal.valueOf(1800));
        activeDeal.setRating(BigDecimal.valueOf(4.9));
        activeDeal.setStartsAt(Instant.now().minusSeconds(60));
        activeDeal.setEndsAt(Instant.now().plusSeconds(120));

        when(bannerRepository.findAllByActiveTrueOrderBySortOrderAscCreatedAtDesc())
                .thenReturn(List.of(expiredBanner, fallbackBanner));
        when(megaMenuService.buildTree(false)).thenReturn(List.of());
        when(dealRepository.findPageActiveAt(any(), any())).thenReturn(new PageImpl<>(List.of(activeDeal)));
        when(dealRepository.findAllByActiveTrueAndStartsAtAfter(any())).thenReturn(List.of());

        when(cacheService.getOrLoad(any(), any(TypeReference.class), any(), any(), any()))
                .thenAnswer(inv -> {
                    Supplier<HomepageResponse> loader = inv.getArgument(3);
                    Function<HomepageResponse, Duration> ttlCap = inv.getArgument(4);
                    HomepageResponse built = loader.get();
                    Duration cap = ttlCap.apply(built);
                    assertThat(cap).isNotNull();
                    assertThat(cap.getSeconds()).isBetween(1L, 120L);
                    return new HomepageResponse(
                            built.serverTime(),
                            built.locale(),
                            built.banners(),
                            built.megaMenu(),
                            List.of(
                                    built.flashDeals().get(0),
                                    new FlashDealDto(
                                            UUID.randomUUID(), "phones", "Expired cached", "Sony", "Spec", "smartphone",
                                            BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.TEN, 90,
                                            Instant.now().minusSeconds(5)
                                    )
                            )
                    );
                });

        HomepageResponse response = service.getHomepage("en");

        assertThat(response.banners()).hasSize(1);
        assertThat(response.banners().get(0).isDefault()).isTrue();
        assertThat(response.flashDeals()).hasSize(1);
        assertThat(response.flashDeals().get(0).title()).isEqualTo("LG OLED");
    }

    @Test
    void createBannerEvictsStorefrontCache() {
        when(bannerRepository.save(any(HeroBanner.class))).thenAnswer(inv -> {
            HeroBanner b = inv.getArgument(0);
            b.setId(UUID.randomUUID());
            return b;
        });

        service.createBanner(new HeroBannerRequest(
                "Title", "عنوان", "Sub", "فرعي", "/hero.jpg",
                "Shop", "تسوق", "/categories", null, null, 0, false, true
        ));

        verify(cacheService).evictAll();
    }
}
