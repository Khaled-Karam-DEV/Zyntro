package com.zyntro.api.storefront.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.storefront.cache.RedisStorefrontCacheService;
import com.zyntro.api.storefront.cache.StorefrontCacheService;
import com.zyntro.api.storefront.config.StorefrontCacheProperties;
import com.zyntro.api.storefront.domain.FlashDeal;
import com.zyntro.api.storefront.domain.HeroBanner;
import com.zyntro.api.storefront.dto.FlashDealDto;
import com.zyntro.api.storefront.dto.FlashDealRequest;
import com.zyntro.api.storefront.dto.HeroBannerDto;
import com.zyntro.api.storefront.dto.HeroBannerRequest;
import com.zyntro.api.storefront.dto.HomepageResponse;
import com.zyntro.api.storefront.dto.MegaMenuNodeDto;
import com.zyntro.api.storefront.repository.FlashDealRepository;
import com.zyntro.api.storefront.repository.HeroBannerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class HomepageService {

    private static final int MAX_HOMEPAGE_DEALS = 50;

    private final HeroBannerRepository heroBannerRepository;
    private final FlashDealRepository flashDealRepository;
    private final MegaMenuService megaMenuService;
    private final StorefrontCacheService cacheService;
    private final StorefrontCacheProperties cacheProperties;

    @Transactional(readOnly = true)
    public HomepageResponse getHomepage(String rawLocale) {
        String locale = MegaMenuService.normalizeLocale(rawLocale);
        boolean arabic = "ar".equals(locale);
        String key = RedisStorefrontCacheService.HOMEPAGE_KEY_PREFIX + locale;

        HomepageResponse cached = cacheService.getOrLoad(
                key,
                new TypeReference<HomepageResponse>() {},
                Duration.ofSeconds(cacheProperties.homepageTtlSeconds()),
                () -> buildHomepage(locale, arabic),
                this::computeNextDealBoundaryTtl
        );

        Instant now = Instant.now();
        List<HeroBannerDto> liveBanners = cached.banners().stream()
                .filter(b -> b.endsAt() == null || b.endsAt().isAfter(now))
                .toList();
        if (liveBanners.isEmpty()) {
            liveBanners = heroBannerRepository.findAllByActiveTrueOrderBySortOrderAscCreatedAtDesc().stream()
                    .filter(HeroBanner::isDefaultBanner)
                    .map(b -> HeroBannerDto.from(b, arabic))
                    .toList();
        }
        List<FlashDealDto> liveDeals = cached.flashDeals().stream()
                .filter(d -> d.endsAt() != null && d.endsAt().isAfter(now))
                .toList();

        return new HomepageResponse(now, cached.locale(), liveBanners, cached.megaMenu(), liveDeals);
    }

    @Transactional(readOnly = true)
    public List<FlashDealDto> getActiveFlashDeals(String rawLocale) {
        boolean arabic = "ar".equals(MegaMenuService.normalizeLocale(rawLocale));
        return flashDealRepository.findPageActiveAt(Instant.now(), PageRequest.of(0, MAX_HOMEPAGE_DEALS))
                .getContent()
                .stream()
                .map(deal -> FlashDealDto.from(deal, arabic))
                .toList();
    }

    @Transactional
    public HeroBannerDto createBanner(HeroBannerRequest request) {
        HeroBanner banner = new HeroBanner();
        applyBannerRequest(banner, request);
        HeroBanner saved = heroBannerRepository.save(banner);
        cacheService.evictAll();
        return HeroBannerDto.from(saved, false);
    }

    @Transactional
    public HeroBannerDto updateBanner(UUID id, HeroBannerRequest request) {
        HeroBanner banner = heroBannerRepository.findById(id)
                .orElseThrow(() -> new AppException("BANNER_NOT_FOUND", "Hero banner not found.", HttpStatus.NOT_FOUND));
        applyBannerRequest(banner, request);
        HeroBanner saved = heroBannerRepository.save(banner);
        cacheService.evictAll();
        return HeroBannerDto.from(saved, false);
    }

    @Transactional
    public void deleteBanner(UUID id) {
        if (!heroBannerRepository.existsById(id)) {
            throw new AppException("BANNER_NOT_FOUND", "Hero banner not found.", HttpStatus.NOT_FOUND);
        }
        heroBannerRepository.deleteById(id);
        cacheService.evictAll();
    }

    @Transactional
    public FlashDealDto createDeal(FlashDealRequest request) {
        FlashDeal deal = new FlashDeal();
        applyDealRequest(deal, request);
        FlashDeal saved = flashDealRepository.save(deal);
        cacheService.evictAll();
        return FlashDealDto.from(saved, false);
    }

    @Transactional
    public FlashDealDto updateDeal(UUID id, FlashDealRequest request) {
        FlashDeal deal = flashDealRepository.findById(id)
                .orElseThrow(() -> new AppException("DEAL_NOT_FOUND", "Flash deal not found.", HttpStatus.NOT_FOUND));
        applyDealRequest(deal, request);
        FlashDeal saved = flashDealRepository.save(deal);
        cacheService.evictAll();
        return FlashDealDto.from(saved, false);
    }

    @Transactional
    public void deleteDeal(UUID id) {
        if (!flashDealRepository.existsById(id)) {
            throw new AppException("DEAL_NOT_FOUND", "Flash deal not found.", HttpStatus.NOT_FOUND);
        }
        flashDealRepository.deleteById(id);
        cacheService.evictAll();
    }

    private HomepageResponse buildHomepage(String locale, boolean arabic) {
        Instant now = Instant.now();
        List<HeroBanner> allActive = heroBannerRepository.findAllByActiveTrueOrderBySortOrderAscCreatedAtDesc();

        List<HeroBanner> scheduled = allActive.stream()
                .filter(b -> !b.isDefaultBanner() && b.isScheduledActive(now))
                .toList();

        List<HeroBanner> effectiveBanners = scheduled.isEmpty()
                ? allActive.stream().filter(HeroBanner::isDefaultBanner).toList()
                : scheduled;

        List<HeroBannerDto> bannerDtos = effectiveBanners.stream()
                .map(b -> HeroBannerDto.from(b, arabic))
                .toList();

        List<MegaMenuNodeDto> menuDtos = megaMenuService.buildTree(arabic);

        List<FlashDealDto> dealDtos = flashDealRepository
                .findPageActiveAt(now, PageRequest.of(0, MAX_HOMEPAGE_DEALS))
                .getContent()
                .stream()
                .map(d -> FlashDealDto.from(d, arabic))
                .toList();

        return new HomepageResponse(now, locale, bannerDtos, menuDtos, dealDtos);
    }

    private Duration computeNextDealBoundaryTtl(HomepageResponse response) {
        Instant now = Instant.now();
        Stream<Instant> activeBannerEnds = response.banners().stream()
                .map(HeroBannerDto::endsAt);
        Stream<Instant> activeDealEnds = response.flashDeals().stream()
                .map(FlashDealDto::endsAt);
        Stream<Instant> upcomingBannerStarts = heroBannerRepository.findAllByActiveTrueOrderBySortOrderAscCreatedAtDesc()
                .stream()
                .map(HeroBanner::getStartsAt);
        Stream<Instant> upcomingDealStarts = flashDealRepository.findAllByActiveTrueAndStartsAtAfter(now)
                .stream()
                .map(FlashDeal::getStartsAt);

        Instant earliestBoundary = Stream.of(activeBannerEnds, activeDealEnds, upcomingBannerStarts, upcomingDealStarts)
                .flatMap(s -> s)
                .filter(Objects::nonNull)
                .filter(t -> t.isAfter(now))
                .min(Instant::compareTo)
                .orElse(null);

        if (earliestBoundary == null) {
            return null;
        }
        return Duration.between(now, earliestBoundary);
    }

    private static void applyBannerRequest(HeroBanner banner, HeroBannerRequest req) {
        banner.setTitleEn(req.titleEn().trim());
        banner.setTitleAr(req.titleAr().trim());
        banner.setSubtitleEn(req.subtitleEn().trim());
        banner.setSubtitleAr(req.subtitleAr().trim());
        banner.setImageUrl(req.imageUrl().trim());
        banner.setCtaLabelEn(req.ctaLabelEn().trim());
        banner.setCtaLabelAr(req.ctaLabelAr().trim());
        banner.setCtaLink(req.ctaLink().trim());
        banner.setStartsAt(req.startsAt());
        banner.setEndsAt(req.endsAt());
        banner.setSortOrder(req.sortOrder());
        banner.setDefaultBanner(req.defaultBanner());
        banner.setActive(req.active());
    }

    private static void applyDealRequest(FlashDeal deal, FlashDealRequest req) {
        deal.setCategorySlug(req.categorySlug().trim());
        deal.setTitleEn(req.titleEn().trim());
        deal.setTitleAr(req.titleAr().trim());
        deal.setBrand(req.brand().trim());
        deal.setSpecSummary(req.specSummary().trim());
        deal.setIconKey(req.iconKey().trim());
        deal.setOriginalPrice(req.originalPrice());
        deal.setDealPrice(req.dealPrice());
        deal.setMonthlyInstallment(req.monthlyInstallment());
        deal.setRating(req.rating());
        deal.setStartsAt(req.startsAt());
        deal.setEndsAt(req.endsAt());
        deal.setSortOrder(req.sortOrder());
        deal.setActive(req.active());
    }
}
