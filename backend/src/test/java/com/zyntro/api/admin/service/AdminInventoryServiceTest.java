package com.zyntro.api.admin.service;

import com.zyntro.api.admin.dto.AdminDtos.AdminInventoryAdjustRequest;
import com.zyntro.api.admin.dto.AdminDtos.AdminInventorySkuDto;
import com.zyntro.api.auth.domain.Role;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.lock.SkuLockService;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.SkuInventoryChangedEvent;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminInventoryServiceTest {

    @Mock
    private SkuInventoryRepository skuInventoryRepository;
    @Mock
    private SkuLockService skuLockService;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;
    @Mock
    private AdminAuditService adminAuditService;

    @InjectMocks
    private AdminInventoryService inventoryService;

    @Test
    void adjustStockRejectsStaleVersionWithOptimisticLockFailure() {
        SkuInventory row = skuRow("IPH-16-256", UUID.randomUUID(), 3, 5L);
        when(skuLockService.acquireSortedLocks(List.of("IPH-16-256"))).thenReturn(() -> {});
        when(skuInventoryRepository.findById("IPH-16-256")).thenReturn(Optional.of(row));

        ZyntroPrincipal principal = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CATALOG_MANAGER, "jti-1", Instant.now().plusSeconds(600), Instant.now()
        );

        assertThatThrownBy(() -> inventoryService.adjustStock(
                "iph-16-256",
                new AdminInventoryAdjustRequest(12, 4L, "Cycle count"),
                principal
        )).isInstanceOf(OptimisticLockingFailureException.class);

        verify(skuInventoryRepository, never()).saveAndFlush(any());
        verify(adminAuditService, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void adjustStockSavesPublishesSyncEventAndLogsAudit() {
        UUID productId = UUID.randomUUID();
        SkuInventory row = skuRow("IPH-16-256", productId, 3, 5L);
        ProductDocument product = ProductDocument.builder()
                .id(productId.toString())
                .nameEn("iPhone 16")
                .nameAr("آيفون 16")
                .build();

        when(skuLockService.acquireSortedLocks(List.of("IPH-16-256"))).thenReturn(() -> {});
        when(skuInventoryRepository.findById("IPH-16-256")).thenReturn(Optional.of(row));
        when(skuInventoryRepository.saveAndFlush(any(SkuInventory.class))).thenAnswer(inv -> {
            SkuInventory s = inv.getArgument(0);
            s.setVersion(6L);
            return s;
        });
        when(productRepository.findById(productId.toString())).thenReturn(Optional.of(product));

        ZyntroPrincipal principal = new ZyntroPrincipal(
                UUID.randomUUID(), Role.CATALOG_MANAGER, "jti-1", Instant.now().plusSeconds(600), Instant.now()
        );

        AdminInventorySkuDto dto = inventoryService.adjustStock(
                "iph-16-256",
                new AdminInventoryAdjustRequest(20, 5L, "Warehouse restock"),
                principal
        );

        assertThat(dto.sku()).isEqualTo("IPH-16-256");
        assertThat(dto.availableQty()).isEqualTo(20);
        assertThat(dto.version()).isEqualTo(6L);
        assertThat(dto.productTitleEn()).isEqualTo("iPhone 16");
        verify(eventPublisher).publishEvent(any(SkuInventoryChangedEvent.class));
        verify(adminAuditService).record(
                eq(principal),
                eq("STOCK_ADJUST"),
                eq("SKU_INVENTORY"),
                eq("IPH-16-256"),
                any(),
                any()
        );
    }

    @Test
    void listLowStockHandlesNullProductIdWithoutNpe() {
        SkuInventory row = skuRow("ORPHAN-SKU", null, 1, 0L);
        when(skuInventoryRepository.findByActiveTrueAndAvailableQtyLessThanEqualOrderByAvailableQtyAscUpdatedAtDesc(
                eq(5), any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(row)));

        var page = inventoryService.listLowStock(5, 0, 20);

        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).sku()).isEqualTo("ORPHAN-SKU");
        assertThat(page.items().get(0).productId()).isNull();
        assertThat(page.items().get(0).productTitleEn()).isEqualTo("ORPHAN-SKU");
    }

    private static SkuInventory skuRow(String sku, UUID productId, int qty, long version) {
        SkuInventory s = new SkuInventory();
        s.setSku(sku);
        s.setProductId(productId);
        s.setPrice(new BigDecimal("50000.00"));
        s.setAvailableQty(qty);
        s.setReservedQty(0);
        s.setActive(true);
        s.setVersion(version);
        return s;
    }
}
