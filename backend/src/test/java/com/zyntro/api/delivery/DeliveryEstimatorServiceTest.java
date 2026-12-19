package com.zyntro.api.delivery;

import com.fasterxml.jackson.core.type.TypeReference;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.delivery.cache.DeliveryCacheService;
import com.zyntro.api.delivery.domain.DeliveryZone;
import com.zyntro.api.delivery.domain.Governorate;
import com.zyntro.api.delivery.domain.PickupStatus;
import com.zyntro.api.delivery.domain.StoreBranch;
import com.zyntro.api.delivery.dto.DeliveryDtos.DeliveryEstimateDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.NearestZoneDto;
import com.zyntro.api.delivery.dto.DeliveryDtos.PickupStoresResponseDto;
import com.zyntro.api.delivery.repository.DeliveryZoneRepository;
import com.zyntro.api.delivery.repository.StoreBranchRepository;
import com.zyntro.api.delivery.service.DeliveryCalendarSupport;
import com.zyntro.api.delivery.service.DeliveryEstimatorService;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliveryEstimatorServiceTest {

    @Mock
    private DeliveryZoneRepository deliveryZoneRepository;
    @Mock
    private StoreBranchRepository storeBranchRepository;
    @Mock
    private DeliveryCacheService deliveryCacheService;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private BrandRepository brandRepository;

    private DeliveryEstimatorService service;
    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), DeliveryCalendarSupport.CAIRO_ZONE);

    private Governorate cairo;
    private DeliveryZone nasrCity;
    private DeliveryZone marsaAlam;
    private DeliveryZone stCatherine;

    @BeforeEach
    void setUp() {
        service = new DeliveryEstimatorService(
                deliveryZoneRepository,
                storeBranchRepository,
                deliveryCacheService,
                productRepository,
                categoryRepository,
                brandRepository,
                fixedClock
        );

        lenient().when(deliveryCacheService.getOrLoad(anyString(), any(TypeReference.class), any(Supplier.class)))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(2)).get());

        cairo = new Governorate();
        cairo.setId(UUID.randomUUID());
        cairo.setCode("cairo");
        cairo.setNameEn("Cairo");
        cairo.setNameAr("القاهرة");
        cairo.setRegion("GREATER_CAIRO");
        cairo.setActive(true);

        nasrCity = buildZone(cairo, "cairo-nasr-city", "Nasr City", "49.00", "200.00", "2500.00", 1, 2, 1, true, true, true, 30.0511, 31.3656);
        marsaAlam = buildZone(cairo, "red-sea-marsa-alam", "Marsa Alam", "129.00", "450.00", "5000.00", 4, 6, 2, false, true, false, 25.0676, 34.8790);
        stCatherine = buildZone(cairo, "south-sinai-st-cath", "Saint Catherine", "150.00", "500.00", "5000.00", 5, 7, 2, false, false, false, 28.5619, 33.9493);
    }

    @Test
    void standardProductUnderThresholdChargesBaseFeeAndReportsGap() {
        stubCatalog("cat-phones", "phones", List.of(), "active-brand",
                product("usb-cable", "cat-phones", "active-brand", ProductStatus.PUBLISHED, "SKU-CABLE", "900.00", 10, Map.of()));
        when(deliveryZoneRepository.findActiveByIdWithGovernorate(nasrCity.getId())).thenReturn(Optional.of(nasrCity));

        DeliveryEstimateDto dto = service.estimateDelivery(nasrCity.getId(), "usb-cable", "SKU-CABLE", 2, "en");

        assertThat(dto.deliveryAvailable()).isTrue();
        assertThat(dto.heavyAppliance()).isFalse();
        assertThat(dto.freeShipping()).isFalse();
        assertThat(dto.itemSubtotal()).isEqualByComparingTo("1800.00");
        assertThat(dto.shippingFee()).isEqualByComparingTo("49.00");
        assertThat(dto.amountForFreeShipping()).isEqualByComparingTo("700.00");
        assertThat(dto.codSupported()).isTrue();
    }

    @Test
    void standardProductMeetingThresholdGetsFreeShipping() {
        stubCatalog("cat-phones", "phones", List.of(), "active-brand",
                product("iphone-16", "cat-phones", "active-brand", ProductStatus.PUBLISHED, "SKU-IP16", "48000.00", 5, Map.of()));
        when(deliveryZoneRepository.findActiveByIdWithGovernorate(nasrCity.getId())).thenReturn(Optional.of(nasrCity));

        DeliveryEstimateDto dto = service.estimateDelivery(nasrCity.getId(), "iphone-16", null, 1, "en");

        assertThat(dto.freeShipping()).isTrue();
        assertThat(dto.shippingFee()).isEqualByComparingTo("0.00");
        assertThat(dto.amountForFreeShipping()).isEqualByComparingTo("0.00");
    }

    @Test
    void large65InchTvIsClassifiedHeavyWithSurchargeAndExtraDays() {
        CategoryDocument tvRoot = category("cat-tvs", "tvs", List.of(), true);
        CategoryDocument oledLeaf = category("cat-oled", "oled-tvs", List.of("cat-tvs"), true);
        BrandDocument brand = brand("brand-lg", true);
        ProductDocument tv = product("lg-c4-65", "cat-oled", "brand-lg", ProductStatus.PUBLISHED,
                "LG-C4-65", "92000.00", 4, Map.of("screen_size_inch", 65));

        when(deliveryZoneRepository.findActiveByIdWithGovernorate(nasrCity.getId())).thenReturn(Optional.of(nasrCity));
        when(productRepository.findBySlug("lg-c4-65")).thenReturn(Optional.of(tv));
        when(categoryRepository.findById("cat-oled")).thenReturn(Optional.of(oledLeaf));
        when(categoryRepository.findAllById(List.of("cat-tvs"))).thenReturn(List.of(tvRoot));
        when(brandRepository.findById("brand-lg")).thenReturn(Optional.of(brand));

        DeliveryEstimateDto dto = service.estimateDelivery(nasrCity.getId(), "lg-c4-65", null, 1, "en");

        assertThat(dto.heavyAppliance()).isTrue();
        assertThat(dto.freeShipping()).isFalse();
        assertThat(dto.shippingFee()).isEqualByComparingTo("249.00");
        assertThat(dto.heavyApplianceSurcharge()).isEqualByComparingTo("200.00");
        assertThat(dto.handlingNote()).contains("two-person");
        // Dispatch Mon Dec 21 + (1+1=2) .. (2+1=3) business days -> Wed Dec 23 – Thu Dec 24
        assertThat(dto.estimatedWindowText()).isEqualTo("Wed, Dec 23 – Thu, Dec 24");
    }

    @Test
    void fiftyFiveInchTvRemainsStandardDelivery() {
        CategoryDocument tvRoot = category("cat-tvs", "tvs", List.of(), true);
        BrandDocument brand = brand("brand-lg", true);
        ProductDocument tv = product("lg-c4-55", "cat-tvs", "brand-lg", ProductStatus.PUBLISHED,
                "LG-C4-55", "65000.00", 6, Map.of("screen_size_inch", 55));

        when(deliveryZoneRepository.findActiveByIdWithGovernorate(nasrCity.getId())).thenReturn(Optional.of(nasrCity));
        when(productRepository.findBySlug("lg-c4-55")).thenReturn(Optional.of(tv));
        when(categoryRepository.findById("cat-tvs")).thenReturn(Optional.of(tvRoot));
        when(brandRepository.findById("brand-lg")).thenReturn(Optional.of(brand));

        DeliveryEstimateDto dto = service.estimateDelivery(nasrCity.getId(), "lg-c4-55", null, 1, "en");

        assertThat(dto.heavyAppliance()).isFalse();
        assertThat(dto.freeShipping()).isTrue();
        assertThat(dto.shippingFee()).isEqualByComparingTo("0.00");
    }

    @Test
    void remoteZonesBlockHeavyOrAllHomeDeliveryCleanly() {
        CategoryDocument fridge = category("cat-fridge", "refrigerators", List.of(), true);
        BrandDocument brand = brand("brand-s", true);
        ProductDocument prod = product("samsung-fridge", "cat-fridge", "brand-s", ProductStatus.PUBLISHED,
                "FR-1", "38000.00", 3, Map.of());

        when(productRepository.findBySlug("samsung-fridge")).thenReturn(Optional.of(prod));
        when(categoryRepository.findById("cat-fridge")).thenReturn(Optional.of(fridge));
        when(brandRepository.findById("brand-s")).thenReturn(Optional.of(brand));
        when(deliveryZoneRepository.findActiveByIdWithGovernorate(marsaAlam.getId())).thenReturn(Optional.of(marsaAlam));
        when(deliveryZoneRepository.findActiveByIdWithGovernorate(stCatherine.getId())).thenReturn(Optional.of(stCatherine));

        DeliveryEstimateDto heavyBlocked = service.estimateDelivery(marsaAlam.getId(), "samsung-fridge", null, 1, "en");
        assertThat(heavyBlocked.deliveryAvailable()).isFalse();
        assertThat(heavyBlocked.shippingFee()).isNull();
        assertThat(heavyBlocked.codSupported()).isFalse();
        assertThat(heavyBlocked.unavailableReason()).contains("Heavy appliance delivery");

        DeliveryEstimateDto homeBlocked = service.estimateDelivery(stCatherine.getId(), "samsung-fridge", null, 1, "en");
        assertThat(homeBlocked.deliveryAvailable()).isFalse();
        assertThat(homeBlocked.unavailableReason()).contains("Home delivery is not available");
    }

    @Test
    void findNearestZoneMatchesClosestInEgyptAndRejectsOutsideEgypt() {
        when(deliveryZoneRepository.findAllActiveWithGovernorate()).thenReturn(List.of(nasrCity, marsaAlam));

        NearestZoneDto inside = service.findNearestZone(30.0520, 31.3660, "en");
        assertThat(inside.inServiceArea()).isTrue();
        assertThat(inside.zone().code()).isEqualTo("cairo-nasr-city");
        assertThat(inside.distanceKm()).isLessThan(1.0);

        NearestZoneDto outside = service.findNearestZone(51.5074, -0.1278, "en");
        assertThat(outside.inServiceArea()).isFalse();
        assertThat(outside.zone()).isNull();

        assertThatThrownBy(() -> service.findNearestZone(999, 31.0, "en"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_COORDINATES", HttpStatus.BAD_REQUEST);
    }

    @Test
    void pickupStoresSortsSelectedGovernorateFirstAndHandlesZeroStock() {
        stubCatalog("cat-phones", "phones", List.of(), "active-brand",
                product("sold-out-phone", "cat-phones", "active-brand", ProductStatus.PUBLISHED, "SKU-0", "12000.00", 0, Map.of()));

        StoreBranch cairoBranch = buildBranch("cairo-citystars", cairo, "Zyntro Citystars", 30.0729, 31.3456, 1);
        Governorate alex = new Governorate();
        alex.setId(UUID.randomUUID());
        alex.setCode("alexandria");
        alex.setNameEn("Alexandria");
        alex.setNameAr("الإسكندرية");
        alex.setRegion("ALEXANDRIA");
        alex.setActive(true);
        StoreBranch alexBranch = buildBranch("alex-san-stefano", alex, "Zyntro San Stefano", 31.2459, 29.9668, 2);

        when(storeBranchRepository.findAllActivePickupWithGovernorate()).thenReturn(List.of(cairoBranch, alexBranch));

        PickupStoresResponseDto response = service.listPickupStores("sold-out-phone", "SKU-0", "alexandria", 31.20, 29.95, "en");

        assertThat(response.totalStoreCount()).isEqualTo(2);
        assertThat(response.readyStoreCount()).isZero();
        assertThat(response.stores().get(0).governorateCode()).isEqualTo("alexandria");
        assertThat(response.stores().get(0).pickupStatus()).isEqualTo(PickupStatus.OUT_OF_STOCK);
        assertThat(response.stores().get(0).distanceKm()).isNotNull();
    }

    @Test
    void hiddenCategoryAncestorReturnsProductNotFound() {
        CategoryDocument inactiveParent = category("cat-parent", "phones", List.of(), false);
        CategoryDocument activeChild = category("cat-child", "flagship-phones", List.of("cat-parent"), true);
        ProductDocument prod = product("hidden-phone", "cat-child", "active-brand", ProductStatus.PUBLISHED, "SKU-H", "20000.00", 5, Map.of());

        when(deliveryZoneRepository.findActiveByIdWithGovernorate(nasrCity.getId())).thenReturn(Optional.of(nasrCity));
        when(productRepository.findBySlug("hidden-phone")).thenReturn(Optional.of(prod));
        when(categoryRepository.findById("cat-child")).thenReturn(Optional.of(activeChild));
        when(categoryRepository.findAllById(List.of("cat-parent"))).thenReturn(List.of(inactiveParent));

        assertThatThrownBy(() -> service.estimateDelivery(nasrCity.getId(), "hidden-phone", null, 1, "en"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("PRODUCT_NOT_FOUND", HttpStatus.NOT_FOUND);
    }

    @Test
    void invalidQuantityThrowsBadRequest() {
        assertThatThrownBy(() -> service.estimateDelivery(nasrCity.getId(), "any-slug", null, 0, "en"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_QUANTITY", HttpStatus.BAD_REQUEST);
    }

    @Test
    void malformedProductSlugThrowsBadRequestWithoutQueryingMongo() {
        when(deliveryZoneRepository.findActiveByIdWithGovernorate(nasrCity.getId())).thenReturn(Optional.of(nasrCity));

        assertThatThrownBy(() -> service.estimateDelivery(nasrCity.getId(), "../bad slug!", null, 1, "en"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("INVALID_PRODUCT_SLUG", HttpStatus.BAD_REQUEST);

        verifyNoInteractions(productRepository);
    }

    @Test
    void nullBrandIdReturnsProductNotFound() {
        CategoryDocument phones = category("cat-phones", "phones", List.of(), true);
        ProductDocument prod = product("orphan-phone", "cat-phones", null, ProductStatus.PUBLISHED, "SKU-O", "10000.00", 5, Map.of());

        when(deliveryZoneRepository.findActiveByIdWithGovernorate(nasrCity.getId())).thenReturn(Optional.of(nasrCity));
        when(productRepository.findBySlug("orphan-phone")).thenReturn(Optional.of(prod));
        when(categoryRepository.findById("cat-phones")).thenReturn(Optional.of(phones));

        assertThatThrownBy(() -> service.estimateDelivery(nasrCity.getId(), "orphan-phone", null, 1, "en"))
                .isInstanceOf(AppException.class)
                .extracting("errorCode", "status")
                .containsExactly("PRODUCT_NOT_FOUND", HttpStatus.NOT_FOUND);
    }

    private void stubCatalog(String catId, String catSlug, List<String> ancestors, String brandId, ProductDocument prod) {
        when(productRepository.findBySlug(prod.getSlug())).thenReturn(Optional.of(prod));
        when(categoryRepository.findById(catId)).thenReturn(Optional.of(category(catId, catSlug, ancestors, true)));
        when(brandRepository.findById(brandId)).thenReturn(Optional.of(brand(brandId, true)));
    }

    private DeliveryZone buildZone(
            Governorate gov, String code, String nameEn,
            String base, String surcharge, String freeThreshold,
            int minDays, int maxDays, int heavyExtraDays,
            boolean cod, boolean home, boolean heavy,
            double lat, double lng
    ) {
        DeliveryZone z = new DeliveryZone();
        z.setId(UUID.randomUUID());
        z.setGovernorate(gov);
        z.setCode(code);
        z.setNameEn(nameEn);
        z.setNameAr(nameEn);
        z.setBaseShippingFee(new BigDecimal(base));
        z.setHeavyApplianceSurcharge(new BigDecimal(surcharge));
        z.setFreeShippingThreshold(freeThreshold != null ? new BigDecimal(freeThreshold) : null);
        z.setMinEtaDays(minDays);
        z.setMaxEtaDays(maxDays);
        z.setHeavyExtraDays(heavyExtraDays);
        z.setCodSupported(cod);
        z.setHomeDeliverySupported(home);
        z.setHeavyDeliverySupported(heavy);
        z.setCenterLat(BigDecimal.valueOf(lat));
        z.setCenterLng(BigDecimal.valueOf(lng));
        z.setActive(true);
        return z;
    }

    private StoreBranch buildBranch(String code, Governorate gov, String name, double lat, double lng, int sortOrder) {
        StoreBranch b = new StoreBranch();
        b.setId(UUID.randomUUID());
        b.setCode(code);
        b.setGovernorate(gov);
        b.setNameEn(name);
        b.setNameAr(name);
        b.setAddressEn("Address");
        b.setAddressAr("العنوان");
        b.setPhone("+20224802101");
        b.setWorkingHoursEn("Daily 10-10");
        b.setWorkingHoursAr("يومياً 10-10");
        b.setLatitude(BigDecimal.valueOf(lat));
        b.setLongitude(BigDecimal.valueOf(lng));
        b.setPickupEnabled(true);
        b.setHeavyPickupEnabled(true);
        b.setActive(true);
        b.setSortOrder(sortOrder);
        return b;
    }

    private CategoryDocument category(String id, String slug, List<String> ancestors, boolean active) {
        CategoryDocument c = new CategoryDocument();
        c.setId(id);
        c.setSlug(slug);
        c.setAncestors(ancestors);
        c.setActive(active);
        return c;
    }

    private BrandDocument brand(String id, boolean active) {
        BrandDocument b = new BrandDocument();
        b.setId(id);
        b.setActive(active);
        return b;
    }

    private ProductDocument product(
            String slug, String categoryId, String brandId, ProductStatus status,
            String sku, String price, int stock, Map<String, Object> specs
    ) {
        ProductVariant variant = ProductVariant.builder()
                .sku(sku)
                .price(new BigDecimal(price))
                .stockQuantity(stock)
                .defaultVariant(true)
                .active(true)
                .build();
        return ProductDocument.builder()
                .id(UUID.randomUUID().toString())
                .slug(slug)
                .categoryId(categoryId)
                .brandId(brandId)
                .status(status)
                .variants(List.of(variant))
                .specs(specs)
                .build();
    }
}
