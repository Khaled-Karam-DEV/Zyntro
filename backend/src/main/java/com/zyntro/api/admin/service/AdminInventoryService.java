package com.zyntro.api.admin.service;

import com.zyntro.api.admin.dto.AdminDtos.AdminInventoryAdjustRequest;
import com.zyntro.api.admin.dto.AdminDtos.AdminInventorySkuDto;
import com.zyntro.api.auth.security.ZyntroPrincipal;
import com.zyntro.api.catalog.dto.CatalogValidationSupport;
import com.zyntro.api.common.api.PagedResponse;
import com.zyntro.api.common.exception.AppException;
import com.zyntro.api.inventory.domain.SkuInventory;
import com.zyntro.api.inventory.lock.SkuLockService;
import com.zyntro.api.inventory.lock.SkuLockService.LockHandle;
import com.zyntro.api.inventory.repository.SkuInventoryRepository;
import com.zyntro.api.inventory.sync.InventorySyncService;
import com.zyntro.api.inventory.sync.SkuInventoryChangedEvent;
import com.zyntro.api.product.domain.ProductDocument;
import com.zyntro.api.product.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminInventoryService {

    public static final int MIN_THRESHOLD = 0;
    public static final int MAX_THRESHOLD = 1000;

    private final SkuInventoryRepository skuInventoryRepository;
    private final SkuLockService skuLockService;
    private final ProductRepository productRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AdminAuditService adminAuditService;

    @Transactional(readOnly = true)
    public PagedResponse<AdminInventorySkuDto> listLowStock(int rawThreshold, int rawPage, int rawSize) {
        int threshold = clampThreshold(rawThreshold);
        int page = AdminAuditService.clampPage(rawPage);
        int size = AdminAuditService.clampSize(rawSize);
        Pageable pageable = PageRequest.of(page, size);

        Page<SkuInventory> result = skuInventoryRepository
                .findByActiveTrueAndAvailableQtyLessThanEqualOrderByAvailableQtyAscUpdatedAtDesc(threshold, pageable);

        Set<String> productIds = result.getContent().stream()
                .map(SkuInventory::getProductId)
                .filter(id -> id != null)
                .map(UUID::toString)
                .collect(Collectors.toSet());

        Map<String, ProductDocument> productsById = new HashMap<>();
        if (!productIds.isEmpty()) {
            productRepository.findAllById(productIds).forEach(p -> productsById.put(p.getId(), p));
        }

        return PagedResponse.from(result, row -> {
            ProductDocument product = row.getProductId() != null
                    ? productsById.get(row.getProductId().toString())
                    : null;
            return toDto(row, product);
        });
    }

    @Transactional
    public AdminInventorySkuDto adjustStock(
            String rawSku,
            AdminInventoryAdjustRequest request,
            ZyntroPrincipal principal
    ) {
        String normalizedSku = InventorySyncService.normalizeSku(rawSku);
        if (normalizedSku.isBlank() || normalizedSku.length() > 100) {
            throw new AppException("INVALID_SKU", "Invalid SKU.", HttpStatus.BAD_REQUEST);
        }

        try (LockHandle ignored = skuLockService.acquireSortedLocks(List.of(normalizedSku))) {
            SkuInventory row = skuInventoryRepository.findById(normalizedSku)
                    .orElseThrow(() -> new AppException("SKU_NOT_FOUND", "SKU not found.", HttpStatus.NOT_FOUND));

            CatalogValidationSupport.verifyOptimisticVersion(request.version(), row.getVersion());

            Map<String, Object> before = snapshotOf(row, null);
            row.setAvailableQty(request.availableQty());
            SkuInventory saved = skuInventoryRepository.saveAndFlush(row);

            Map<String, Object> after = snapshotOf(saved, request.reason().trim());
            adminAuditService.record(principal, "STOCK_ADJUST", "SKU_INVENTORY", saved.getSku(), before, after);

            if (saved.getProductId() != null) {
                eventPublisher.publishEvent(new SkuInventoryChangedEvent(Set.of(saved.getProductId())));
            }

            ProductDocument product = saved.getProductId() != null
                    ? productRepository.findById(saved.getProductId().toString()).orElse(null)
                    : null;
            return toDto(saved, product);
        }
    }

    public static int clampThreshold(int rawThreshold) {
        return Math.max(MIN_THRESHOLD, Math.min(rawThreshold, MAX_THRESHOLD));
    }

    private static AdminInventorySkuDto toDto(SkuInventory row, ProductDocument product) {
        String titleEn = product != null && product.getNameEn() != null ? product.getNameEn() : row.getSku();
        String titleAr = product != null && product.getNameAr() != null ? product.getNameAr() : titleEn;
        return new AdminInventorySkuDto(
                row.getSku(),
                row.getProductId(),
                titleEn,
                titleAr,
                row.getAvailableQty(),
                row.getReservedQty(),
                row.getVersion(),
                row.getUpdatedAt()
        );
    }

    private static Map<String, Object> snapshotOf(SkuInventory row, String reason) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("sku", row.getSku());
        map.put("productId", row.getProductId() != null ? row.getProductId().toString() : null);
        map.put("availableQty", row.getAvailableQty());
        map.put("reservedQty", row.getReservedQty());
        map.put("version", row.getVersion());
        if (reason != null) {
            map.put("reason", reason);
        }
        return map;
    }
}
