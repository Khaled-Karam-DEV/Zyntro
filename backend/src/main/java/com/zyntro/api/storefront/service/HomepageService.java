package com.zyntro.api.storefront.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.repository.ProductRepository;
import com.zyntro.api.product.service.ProductProjectionSupport;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

@Service
public class HomepageService {

    private static final int MAX_HOMEPAGE_DEALS = 50;

    private static final Map<UUID, String> SEEDED_FLASH_DEAL_SLUGS = Map.ofEntries(
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555101"), "lg-oled-evo-c4-65"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555102"), "sony-ps5-slim-disc-1tb"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555103"), "samsung-bespoke-french-640l"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555104"), "macbook-air-15-m3"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555105"), "samsung-galaxy-s26-ultra"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555106"), "apple-airpods-pro-2-usbc"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555107"), "samsung-galaxy-watch-ultra-47mm"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555108"), "asus-rog-zephyrus-g16-oled"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555109"), "tornado-36l-digital-grill"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555110"), "sonos-era-300-atmos"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555111"), "iphone-16-pro-max"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555112"), "samsung-qn90d-neo-qled-65"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555113"), "sony-ps5-dualsense-edge-pro"),
            Map.entry(UUID.fromString("55555555-5555-5555-5555-555555555114"), "xiaomi-14-ultra-5g")
    );

    private final HeroBannerRepository heroBannerRepository;
    private final FlashDealRepository flashDealRepository;
    private final MegaMenuService megaMenuService;
    private final StorefrontCacheService cacheService;
    private final StorefrontCacheProperties cacheProperties;
    private final ProductRepository productRepository;
    private final MediaStorageService mediaStorageService;

    public HomepageService(
            HeroBannerRepository heroBannerRepository,
            FlashDealRepository flashDealRepository,
            MegaMenuService megaMenuService,
            StorefrontCacheService cacheService,
            StorefrontCacheProperties cacheProperties
    ) {
        this(
                heroBannerRepository,
                flashDealRepository,
                megaMenuService,
                cacheService,
                cacheProperties,
                null,
                null
        );
    }

    @Autowired
    public HomepageService(
            HeroBannerRepository heroBannerRepository,
            FlashDealRepository flashDealRepository,
            MegaMenuService megaMenuService,
            StorefrontCacheService cacheService,
            StorefrontCacheProperties cacheProperties,
            @Autowired(required = false) ProductRepository productRepository,
            @Autowired(required = false) MediaStorageService mediaStorageService
    ) {
        this.heroBannerRepository = heroBannerRepository;
        this.flashDealRepository = flashDealRepository;
        this.megaMenuService = megaMenuService;
        this.cacheService = cacheService;
        this.cacheProperties = cacheProperties;
        this.productRepository = productRepository;
        this.mediaStorageService = mediaStorageService;
    }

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
        List<FlashDeal> deals = flashDealRepository
                .findPageActiveAt(Instant.now(), PageRequest.of(0, MAX_HOMEPAGE_DEALS))
                .getContent();
        return enrichDeals(deals, arabic);
    }

    @Transactional(readOnly = true)
    public List<HeroBannerDto> listAllBanners(String rawLocale) {
        boolean arabic = "ar".equals(MegaMenuService.normalizeLocale(rawLocale));
        return heroBannerRepository.findAllByOrderBySortOrderAscCreatedAtDesc().stream()
                .map(b -> HeroBannerDto.from(b, arabic))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FlashDealDto> listAllDeals(String rawLocale) {
        boolean arabic = "ar".equals(MegaMenuService.normalizeLocale(rawLocale));
        return enrichDeals(flashDealRepository.findAllByOrderBySortOrderAscCreatedAtDesc(), arabic);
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

        List<FlashDeal> deals = flashDealRepository
                .findPageActiveAt(now, PageRequest.of(0, MAX_HOMEPAGE_DEALS))
                .getContent();
        List<FlashDealDto> dealDtos = enrichDeals(deals, arabic);

        return new HomepageResponse(now, locale, bannerDtos, menuDtos, dealDtos);
    }

    private List<FlashDealDto> enrichDeals(List<FlashDeal> deals, boolean arabic) {
        if (deals == null || deals.isEmpty()) {
            return List.of();
        }
        Set<String> targetSlugs = new LinkedHashSet<>();
        for (FlashDeal deal : deals) {
            if (deal.getId() != null) {
                String slug = SEEDED_FLASH_DEAL_SLUGS.get(deal.getId());
                if (slug != null) {
                    targetSlugs.add(slug);
                }
            }
        }
        Map<String, ProductDocument> productsBySlug = new LinkedHashMap<>();
        if (productRepository != null && !targetSlugs.isEmpty()) {
            for (ProductDocument prod : productRepository.findBySlugIn(targetSlugs)) {
                if (prod.getSlug() != null) {
                    productsBySlug.put(prod.getSlug(), prod);
                }
            }
        }
        return deals.stream()
                .map(deal -> {
                    String slug = deal.getId() != null ? SEEDED_FLASH_DEAL_SLUGS.get(deal.getId()) : null;
                    ProductDocument product = slug != null ? productsBySlug.get(slug) : null;
                    String primaryImg = product != null
                            ? ProductProjectionSupport.resolvePrimaryImageUrl(product, mediaStorageService)
                            : null;
                    return FlashDealDto.from(deal, arabic, slug, primaryImg);
                })
                .toList();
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
