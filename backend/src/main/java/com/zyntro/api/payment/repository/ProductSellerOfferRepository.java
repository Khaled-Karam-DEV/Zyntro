package com.zyntro.api.payment.repository;

import com.zyntro.api.payment.domain.ProductSellerOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductSellerOfferRepository extends JpaRepository<ProductSellerOffer, UUID> {

    List<ProductSellerOffer> findByProductIdAndBaseSkuAndActiveTrue(UUID productId, String baseSku);

    List<ProductSellerOffer> findByOfferSkuIn(Collection<String> offerSkus);

    Optional<ProductSellerOffer> findByOfferSkuAndActiveTrue(String offerSku);

    long countByProductIdAndBaseSku(UUID productId, String baseSku);

    boolean existsByOfferSku(String offerSku);
}
