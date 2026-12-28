package com.texity.udgirfashion.catalog.repository;

import com.texity.udgirfashion.catalog.entity.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    List<ProductVariant> findByProductIdOrderByIdAsc(Long productId);

    Optional<ProductVariant> findByIdAndProductId(Long id, Long productId);

    boolean existsByMerchantIdAndSkuIgnoreCase(Long merchantId, String sku);

    Optional<ProductVariant> findByMerchantIdAndSkuIgnoreCase(Long merchantId, String sku);

    long countByProductId(Long productId);
}
