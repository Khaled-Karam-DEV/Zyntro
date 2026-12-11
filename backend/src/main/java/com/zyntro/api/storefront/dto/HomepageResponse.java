package com.zyntro.api.storefront.dto;

import java.time.Instant;
import java.util.List;

public record HomepageResponse(
        Instant serverTime,
        String locale,
        List<HeroBannerDto> banners,
        List<MegaMenuNodeDto> megaMenu,
        List<FlashDealDto> flashDeals
) {
}
