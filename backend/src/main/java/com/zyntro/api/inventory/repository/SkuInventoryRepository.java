package com.zyntro.api.inventory.repository;

import com.zyntro.api.inventory.domain.SkuInventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface SkuInventoryRepository extends JpaRepository<SkuInventory, String> {

    List<SkuInventory> findBySkuIn(Collection<String> skus);

    List<SkuInventory> findByProductId(UUID productId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE SkuInventory s
            SET s.availableQty = s.availableQty - :qty,
                s.version = s.version + 1,
                s.updatedAt = CURRENT_TIMESTAMP
            WHERE s.sku = :sku
              AND s.active = true
              AND s.availableQty >= :qty
            """)
    int decrementAvailableQty(@Param("sku") String sku, @Param("qty") int qty);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE SkuInventory s
            SET s.availableQty = s.availableQty + :qty,
                s.version = s.version + 1,
                s.updatedAt = CURRENT_TIMESTAMP
            WHERE s.sku = :sku
            """)
    int incrementAvailableQty(@Param("sku") String sku, @Param("qty") int qty);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE SkuInventory s SET s.active = false, s.availableQty = 0, s.version = s.version + 1, s.updatedAt = CURRENT_TIMESTAMP WHERE s.productId = :productId")
    int deactivateByProductId(@Param("productId") UUID productId);
}
