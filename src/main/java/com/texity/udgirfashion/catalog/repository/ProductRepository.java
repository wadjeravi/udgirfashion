package com.texity.udgirfashion.catalog.repository;

import com.texity.udgirfashion.catalog.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /** Always used for merchant calls, so another merchant's product looks like it doesn't exist. */
    Optional<Product> findByIdAndMerchantId(Long id, Long merchantId);

    boolean existsByMerchantIdAndSlug(Long merchantId, String slug);
}
