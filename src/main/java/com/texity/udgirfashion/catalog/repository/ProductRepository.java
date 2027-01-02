package com.texity.udgirfashion.catalog.repository;

import com.texity.udgirfashion.catalog.entity.Product;
import com.texity.udgirfashion.catalog.entity.ProductStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    /** A product is visible to customers only when all of these hold (design doc §6). */
    String VISIBLE = """
             p.status = ACTIVE and p.blocked = false and m.status = 'ACTIVE' and c.active = true
             and exists (select 1 from ProductVariant av where av.productId = p.id and av.active = true)
            """;

    /** Full-text search is a PostgreSQL feature with no JPQL equivalent, so that one condition uses sql(). */
    String SEARCH = """
             (:q = ''
              or cast(sql('(? @@ plainto_tsquery(''english'', ?))', p.searchVector, :q) as Boolean) = true
              or p.title ilike :qLike escape '!')
            """;

    /** One row of the merchant and admin lists. */
    record ListRow(Product product, Long variantCount, Long totalStock) {
    }

    /** Always used for merchant calls, so another merchant's product looks like it doesn't exist. */
    Optional<Product> findByIdAndMerchantId(Long id, Long merchantId);

    boolean existsByMerchantIdAndSlug(Long merchantId, String slug);

    /** A null filter (or empty text) matches everything. */
    @Query(value = """
            select new com.texity.udgirfashion.catalog.repository.ProductRepository$ListRow(p,
                (select count(v) from ProductVariant v where v.productId = p.id),
                (select coalesce(sum(v.stockQty), 0) from ProductVariant v where v.productId = p.id))
            from Product p
            where (:merchantId is null or p.merchantId = :merchantId)
              and (:status is null or p.status = :status)
              and (:blocked is null or p.blocked = :blocked)
              and""" + SEARCH,
            countQuery = """
            select count(p) from Product p
            where (:merchantId is null or p.merchantId = :merchantId)
              and (:status is null or p.status = :status)
              and (:blocked is null or p.blocked = :blocked)
              and""" + SEARCH)
    Page<ListRow> findList(@Param("merchantId") Long merchantId, @Param("status") ProductStatus status,
                           @Param("blocked") Boolean blocked, @Param("q") String q, @Param("qLike") String qLike,
                           Pageable pageable);

    /** Customer feed. A null filter (or empty text) matches everything; categoryIds is used only when filterCategory is true. */
    @Query("""
            select p from Product p
            join Merchant m on m.id = p.merchantId
            join Category c on c.id = p.categoryId
            where (:filterCategory = false or p.categoryId in :categoryIds
                   or exists (select 1 from ProductCategory pc where pc.productId = p.id and pc.categoryId in :categoryIds))
              and (:brand = '' or lower(p.brand) = lower(:brand))
              and (:minPrice is null or p.listPrice >= :minPrice)
              and (:maxPrice is null or p.listPrice <= :maxPrice)
              and (:onlyInStock = false or p.inStock = true)
              and""" + SEARCH + " and" + VISIBLE)
    Page<Product> findFeed(@Param("filterCategory") boolean filterCategory, @Param("categoryIds") Collection<Long> categoryIds,
                           @Param("brand") String brand, @Param("minPrice") BigDecimal minPrice,
                           @Param("maxPrice") BigDecimal maxPrice, @Param("onlyInStock") boolean onlyInStock,
                           @Param("q") String q, @Param("qLike") String qLike, Pageable pageable);

    @Query("""
            select p from Product p
            join Merchant m on m.id = p.merchantId
            join Category c on c.id = p.categoryId
            where p.id = :id and""" + VISIBLE)
    Optional<Product> findVisibleById(@Param("id") Long id);

    /** list_price and list_mrp come from the cheapest active variant. */
    @Modifying
    @Query("""
            update Product p set
                p.listPrice = (select v.sellingPrice from ProductVariant v
                               where v.productId = p.id and v.active = true order by v.sellingPrice, v.id limit 1),
                p.listMrp = (select v.mrp from ProductVariant v
                             where v.productId = p.id and v.active = true order by v.sellingPrice, v.id limit 1),
                p.inStock = case when exists (select 1 from ProductVariant v
                             where v.productId = p.id and v.active = true and v.stockQty > v.reservedQty) then true else false end
            where p.id in :ids
            """)
    int refreshListing(@Param("ids") Collection<Long> ids);

    @Modifying
    @Query("""
            update Product p set p.primaryImageKey =
                (select i.filePath from ProductImage i where i.productId = p.id order by i.sortOrder, i.id limit 1)
            where p.id = :id
            """)
    int refreshPrimaryImage(@Param("id") Long id);
}
