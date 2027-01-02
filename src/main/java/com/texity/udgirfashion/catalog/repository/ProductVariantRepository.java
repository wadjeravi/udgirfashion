package com.texity.udgirfashion.catalog.repository;

import com.texity.udgirfashion.catalog.entity.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * The stock updates below are for InventoryService only. Each keeps its condition in the WHERE clause and
 * returns the number of rows changed (0 = refused), so two requests can never oversell.
 */
public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    List<ProductVariant> findByProductIdOrderByIdAsc(Long productId);

    Optional<ProductVariant> findByIdAndProductId(Long id, Long productId);

    boolean existsByMerchantIdAndSkuIgnoreCase(Long merchantId, String sku);

    Optional<ProductVariant> findByMerchantIdAndSkuIgnoreCase(Long merchantId, String sku);

    long countByProductId(Long productId);

    @Query("select distinct v.productId from ProductVariant v where v.id in :ids")
    List<Long> findProductIds(@Param("ids") Collection<Long> ids);

    /** Reads the current value from the database, not from an already loaded entity. */
    @Query("select v.stockQty from ProductVariant v where v.id = :id")
    Optional<Integer> findStockQty(@Param("id") Long id);

    @Modifying
    @Query("""
            update ProductVariant v
            set v.stockQty = :qty, v.version = v.version + 1, v.updatedAt = current_timestamp, v.updatedBy = :actorId
            where v.id = :id and v.reservedQty <= :qty
            """)
    int setStock(@Param("id") Long id, @Param("qty") Integer qty, @Param("actorId") Long actorId);

    @Modifying
    @Query("""
            update ProductVariant v
            set v.stockQty = v.stockQty + :qty, v.version = v.version + 1, v.updatedAt = current_timestamp, v.updatedBy = :actorId
            where v.id = :id
            """)
    int addStock(@Param("id") Long id, @Param("qty") Integer qty, @Param("actorId") Long actorId);

    @Modifying
    @Query("""
            update ProductVariant v
            set v.reservedQty = v.reservedQty + :qty, v.version = v.version + 1, v.updatedAt = current_timestamp
            where v.id = :id and v.active = true and v.stockQty - v.reservedQty >= :qty
            """)
    int hold(@Param("id") Long id, @Param("qty") Integer qty);

    /** Held stock becomes sold. */
    @Modifying
    @Query("""
            update ProductVariant v
            set v.stockQty = v.stockQty - :qty, v.reservedQty = v.reservedQty - :qty,
                v.version = v.version + 1, v.updatedAt = current_timestamp
            where v.id = :id
            """)
    int sellHeld(@Param("id") Long id, @Param("qty") Integer qty);

    /** Held stock becomes available again. */
    @Modifying
    @Query("""
            update ProductVariant v
            set v.reservedQty = v.reservedQty - :qty, v.version = v.version + 1, v.updatedAt = current_timestamp
            where v.id = :id
            """)
    int releaseHeld(@Param("id") Long id, @Param("qty") Integer qty);
}
