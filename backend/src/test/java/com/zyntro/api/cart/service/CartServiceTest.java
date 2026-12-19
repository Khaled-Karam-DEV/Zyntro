package com.zyntro.api.cart.service;

import com.zyntro.api.cart.config.CartProperties;
import com.zyntro.api.cart.store.CartStore;
import com.zyntro.api.cart.store.CartStore.StoredCart;
import com.zyntro.api.cart.store.CartStore.StoredCartItem;
import com.zyntro.api.catalog.domain.BrandDocument;
import com.zyntro.api.catalog.domain.CategoryDocument;
import com.zyntro.api.catalog.repository.BrandRepository;
import com.zyntro.api.catalog.repository.CategoryRepository;
import com.zyntro.api.coupon.service.CouponService;
import com.zyntro.api.delivery.service.DeliveryEstimatorService;
import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.media.service.MediaStorageService;
import com.zyntro.api.payment.repository.ProductSellerOfferRepository;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.domain.ProductStatus;
import com.zyntro.api.product.domain.ProductVariant;
import com.zyntro.api.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CartServiceTest {

    @Test
    void mergeGuestCartClampsQuantityToAvailableStockAndDeletesGuestKey() {
        CartStore cartStore = mock(CartStore.class);
        CartProperties props = new CartProperties(30, 14, 25, 10);
        SkuInventoryRepository invRepo = mock(SkuInventoryRepository.class);
        ProductRepository productRepo = mock(ProductRepository.class);
        CategoryRepository catRepo = mock(CategoryRepository.class);
        BrandRepository brandRepo = mock(BrandRepository.class);
        MediaStorageService media = mock(MediaStorageService.class);
        DeliveryEstimatorService delivery = mock(DeliveryEstimatorService.class);
        CouponService coupon = mock(CouponService.class);
        ProductSellerOfferRepository offerRepo = mock(ProductSellerOfferRepository.class);

        CartService service = new CartService(cartStore, props, invRepo, productRepo, catRepo, brandRepo, media, delivery, coupon, offerRepo);

        UUID userId = UUID.randomUUID();
        String guestToken = UUID.randomUUID().toString();
        UUID productId = UUID.randomUUID();

        when(cartStore.loadGuestCart(guestToken)).thenReturn(new StoredCart(
                List.of(new StoredCartItem("SKU-A", 4, Instant.now())), null
        ));
        when(cartStore.loadUserCart(userId.toString())).thenReturn(new StoredCart(
                List.of(new StoredCartItem("SKU-A", 2, Instant.now())), null
        ));

        SkuInventory inv = new SkuInventory();
        inv.setSku("SKU-A");
        inv.setProductId(productId);
        inv.setPrice(new BigDecimal("1000.00"));
        inv.setAvailableQty(3);
        inv.setActive(true);
        when(invRepo.findBySkuIn(Set.of("SKU-A"))).thenReturn(List.of(inv));

        ProductVariant variant = ProductVariant.builder().sku("SKU-A").labelEn("Std").labelAr("عادي").active(true).price(new BigDecimal("9999.00")).build();
        ProductDocument product = ProductDocument.builder()
                .id(productId.toString())
                .slug("prod-a")
                .brandId("brand-1")
                .categoryId("cat-1")
                .status(ProductStatus.PUBLISHED)
                .nameEn("Prod A")
                .nameAr("منتج أ")
                .variants(List.of(variant))
                .build();
        BrandDocument brand = BrandDocument.builder().id("brand-1").slug("brand").nameEn("Brand").nameAr("براند").active(true).build();
        CategoryDocument cat = CategoryDocument.builder().id("cat-1").slug("phones").nameEn("Phones").nameAr("هواتف").active(true).build();

        when(productRepo.findByVariantsSkuIn(any())).thenReturn(List.of(product));
        when(brandRepo.findAllById(any())).thenReturn(List.of(brand));
        when(catRepo.findAllById(any())).thenReturn(List.of(cat));

        var result = service.mergeGuestCartIntoUser(guestToken, userId, "en");

        ArgumentCaptor<StoredCart> savedCaptor = ArgumentCaptor.forClass(StoredCart.class);
        verify(cartStore).saveUserCart(eq(userId.toString()), savedCaptor.capture());
        verify(cartStore).deleteGuestCart(guestToken);

        assertEquals(3, savedCaptor.getValue().items().get(0).quantity());
        // Live price comes from PostgreSQL sku_inventory (1000.00), never stale MongoDB (9999.00)
        assertEquals(new BigDecimal("1000.00"), result.items().get(0).unitPrice());
        assertEquals(new BigDecimal("3000.00"), result.subtotal());
    }
}
