package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.dto.MerchantProductView;
import com.texity.udgirfashion.catalog.dto.ProductCard;
import com.texity.udgirfashion.catalog.dto.ProductFeedFilter;
import com.texity.udgirfashion.catalog.dto.ProductSummary;
import com.texity.udgirfashion.catalog.dto.PublicProductView;
import com.texity.udgirfashion.catalog.entity.Category;
import com.texity.udgirfashion.catalog.entity.Product;
import com.texity.udgirfashion.catalog.entity.ProductStatus;
import com.texity.udgirfashion.catalog.entity.ProductVariant;
import com.texity.udgirfashion.catalog.repository.CategoryRepository;
import com.texity.udgirfashion.catalog.repository.ProductImageRepository;
import com.texity.udgirfashion.catalog.repository.ProductRepository;
import com.texity.udgirfashion.catalog.repository.ProductVariantRepository;
import com.texity.udgirfashion.common.api.PageResult;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.media.service.ImageUrls;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Builds what the APIs return. Customer queries apply the visibility rule (design doc §6). */
@Service
@Transactional(readOnly = true)
public class ProductViewService {

    /** A product is visible to customers only when all of these hold. */
    static final String VISIBLE = """
            p.status = 'ACTIVE' AND NOT p.is_blocked AND m.status = 'ACTIVE' AND c.is_active
            AND EXISTS (SELECT 1 FROM product_variant vv WHERE vv.product_id = p.id AND vv.is_active)
            """;

    private static final Map<String, String> FEED_SORTS = Map.of(
            "NEWEST", "p.created_at DESC, p.id DESC",
            "PRICE_ASC", "p.list_price ASC NULLS LAST, p.id",
            "PRICE_DESC", "p.list_price DESC NULLS LAST, p.id",
            "POPULAR", "p.sold_count DESC, p.id DESC",
            "RATING", "p.rating_avg DESC, p.rating_count DESC, p.id DESC");

    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final ProductImageRepository images;
    private final CategoryRepository categories;
    private final ProductCategoryStore extraCategories;
    private final ImageUrls urls;
    private final JdbcClient jdbc;

    public ProductViewService(ProductRepository products, ProductVariantRepository variants, ProductImageRepository images,
                              CategoryRepository categories, ProductCategoryStore extraCategories, ImageUrls urls, JdbcClient jdbc) {
        this.products = products;
        this.variants = variants;
        this.images = images;
        this.categories = categories;
        this.extraCategories = extraCategories;
        this.urls = urls;
        this.jdbc = jdbc;
    }

    public MerchantProductView merchantView(long productId) {
        Product p = products.findById(productId).orElseThrow(() -> BusinessException.notFound("Product"));
        List<MerchantProductView.Variant> vs = variants.findByProductIdOrderByIdAsc(productId).stream()
                .map(v -> new MerchantProductView.Variant(v.getId(), v.getSku(), v.getOptions(), v.getMrp(), v.getSellingPrice(),
                        v.getStockQty(), v.getReservedQty(), v.getStockQty() - v.getReservedQty(), v.getWeightGrams(),
                        v.getNetQuantity(), v.getBarcode(), v.isActive(), v.getVersion()))
                .toList();
        List<MerchantProductView.Image> is = images.findByProductIdOrderBySortOrderAscIdAsc(productId).stream()
                .map(i -> new MerchantProductView.Image(i.getId(), urls.url(i.getFilePath()), i.getFilePath(), i.getOptionFilter(),
                        i.getAltText(), i.getWidth(), i.getHeight(), i.getSortOrder()))
                .toList();
        return new MerchantProductView(p.getId(), p.getMerchantId(), p.getStatus().name(), p.isBlocked(), p.getBlockedReason(),
                p.getCategoryId(), extraCategories.list(productId), p.getTitle(), p.getSlug(), p.getDescription(), p.getBrand(),
                p.getHsnCode(), p.getAttributes(), p.getSizeChart(), p.getCountryOfOrigin(), p.getManufacturerInfo(),
                p.getListPrice(), p.getListMrp(), Boolean.TRUE.equals(p.getInStock()), urls.url(p.getPrimaryImageKey()),
                p.getVersion(), p.getCreatedAt(), p.getUpdatedAt(), vs, is);
    }

    /** Merchant list (merchantId set) or admin list (merchantId optional). */
    public PageResult<ProductSummary> list(Long merchantId, String status, Boolean blocked, String q, int page, int size) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        Map<String, Object> params = new HashMap<>();
        if (merchantId != null) {
            where.append(" AND p.merchant_id = :merchantId");
            params.put("merchantId", merchantId);
        }
        if (status != null && !status.isBlank()) {
            where.append(" AND p.status = :status");
            params.put("status", parseStatus(status));
        }
        if (blocked != null) {
            where.append(" AND p.is_blocked = :blocked");
            params.put("blocked", blocked);
        }
        addSearch(q, where, params);
        long total = jdbc.sql("SELECT count(*) FROM product p" + where).params(params).query(Long.class).single();
        params.put("limit", size);
        params.put("offset", (long) page * size);
        List<ProductSummary> items = jdbc.sql("""
                SELECT p.id, p.merchant_id, p.title, p.status, p.is_blocked, p.category_id, p.list_price, p.list_mrp,
                       p.in_stock, p.primary_image_key, p.updated_at,
                       (SELECT count(*) FROM product_variant v WHERE v.product_id = p.id) AS variant_count,
                       (SELECT coalesce(sum(v.stock_qty), 0) FROM product_variant v WHERE v.product_id = p.id) AS total_stock
                FROM product p""" + where + " ORDER BY p.updated_at DESC, p.id DESC LIMIT :limit OFFSET :offset")
                .params(params)
                .query((rs, n) -> new ProductSummary(rs.getLong("id"), rs.getLong("merchant_id"), rs.getString("title"),
                        rs.getString("status"), rs.getBoolean("is_blocked"), rs.getLong("category_id"),
                        rs.getBigDecimal("list_price"), rs.getBigDecimal("list_mrp"), rs.getBoolean("in_stock"),
                        urls.url(rs.getString("primary_image_key")), rs.getInt("variant_count"), rs.getInt("total_stock"),
                        rs.getTimestamp("updated_at").toInstant()))
                .list();
        return new PageResult<>(items, page, size, total);
    }

    /** Customer feed and search. A category also matches its sub-categories and products listed there as extra. */
    public PageResult<ProductCard> feed(ProductFeedFilter f) {
        String sort = f.sort() == null || f.sort().isBlank() ? "NEWEST" : f.sort().toUpperCase(Locale.ROOT);
        String orderBy = FEED_SORTS.get(sort);
        if (orderBy == null) {
            throw BusinessException.invalid("sort", "INVALID_VALUE", "sort must be one of " + FEED_SORTS.keySet());
        }
        StringBuilder sql = new StringBuilder();
        StringBuilder where = new StringBuilder(" WHERE ").append(VISIBLE);
        Map<String, Object> params = new HashMap<>();
        if (f.categoryId() != null) {
            sql.append("""
                    WITH RECURSIVE cat AS (
                        SELECT id FROM category WHERE id = :categoryId
                        UNION SELECT c2.id FROM category c2 JOIN cat ON c2.parent_id = cat.id)
                    """);
            where.append("""
                     AND (p.category_id IN (SELECT id FROM cat)
                          OR EXISTS (SELECT 1 FROM product_category pc WHERE pc.product_id = p.id AND pc.category_id IN (SELECT id FROM cat)))
                    """);
            params.put("categoryId", f.categoryId());
        }
        addSearch(f.q(), where, params);
        if (f.brand() != null && !f.brand().isBlank()) {
            where.append(" AND lower(p.brand) = lower(:brand)");
            params.put("brand", f.brand().trim());
        }
        if (f.minPrice() != null) {
            where.append(" AND p.list_price >= :minPrice");
            params.put("minPrice", f.minPrice());
        }
        if (f.maxPrice() != null) {
            where.append(" AND p.list_price <= :maxPrice");
            params.put("maxPrice", f.maxPrice());
        }
        if (Boolean.TRUE.equals(f.inStock())) {
            where.append(" AND p.in_stock");
        }
        String from = " FROM product p JOIN merchant m ON m.id = p.merchant_id JOIN category c ON c.id = p.category_id";
        long total = jdbc.sql(sql + "SELECT count(*)" + from + where).params(params).query(Long.class).single();
        params.put("limit", f.size());
        params.put("offset", (long) f.page() * f.size());
        List<ProductCard> items = jdbc.sql(sql + """
                        SELECT p.id, p.title, p.brand, p.list_price, p.list_mrp, p.in_stock, p.primary_image_key,
                               p.rating_avg, p.rating_count""" + from + where + " ORDER BY " + orderBy + " LIMIT :limit OFFSET :offset")
                .params(params)
                .query((rs, n) -> new ProductCard(rs.getLong("id"), rs.getString("title"), rs.getString("brand"),
                        rs.getBigDecimal("list_price"), rs.getBigDecimal("list_mrp"), rs.getBoolean("in_stock"),
                        urls.url(rs.getString("primary_image_key")), rs.getBigDecimal("rating_avg"), rs.getInt("rating_count")))
                .list();
        return new PageResult<>(items, f.page(), f.size(), total);
    }

    /** The customer product page. Hidden products are "not found". */
    public PublicProductView publicView(long productId) {
        record Extra(String storeName, BigDecimal ratingAvg, int ratingCount) {
        }
        List<Extra> visible = jdbc.sql("""
                        SELECT m.store_name, p.rating_avg, p.rating_count
                        FROM product p JOIN merchant m ON m.id = p.merchant_id JOIN category c ON c.id = p.category_id
                        WHERE p.id = :id""" + " AND " + VISIBLE)
                .param("id", productId)
                .query((rs, n) -> new Extra(rs.getString(1), rs.getBigDecimal(2), rs.getInt(3)))
                .list();
        if (visible.isEmpty()) {
            throw BusinessException.notFound("Product");
        }
        Extra extra = visible.getFirst();
        Product p = products.findById(productId).orElseThrow(() -> BusinessException.notFound("Product"));
        Category category = categories.findById(p.getCategoryId()).orElseThrow();
        List<ProductVariant> active = variants.findByProductIdOrderByIdAsc(productId).stream().filter(ProductVariant::isActive).toList();
        List<PublicProductView.Variant> vs = active.stream()
                .map(v -> new PublicProductView.Variant(v.getId(), v.getOptions(), v.getMrp(), v.getSellingPrice(),
                        v.getStockQty() > v.getReservedQty(), v.getNetQuantity()))
                .toList();
        List<PublicProductView.Image> is = images.findByProductIdOrderBySortOrderAscIdAsc(productId).stream()
                .map(i -> new PublicProductView.Image(urls.url(i.getFilePath()), i.getOptionFilter(), i.getAltText()))
                .toList();
        return new PublicProductView(p.getId(), p.getTitle(), p.getDescription(), p.getBrand(),
                new PublicProductView.Category(category.getId(), category.getName()),
                p.getAttributes(), p.getSizeChart(), p.getCountryOfOrigin(), p.getManufacturerInfo(),
                p.getListPrice(), p.getListMrp(), Boolean.TRUE.equals(p.getInStock()),
                extra.ratingAvg(), extra.ratingCount(),
                new PublicProductView.Seller(p.getMerchantId(), extra.storeName()),
                new PublicProductView.ReturnPolicy(category.isReturnable(), category.getReturnWindowDays()),
                vs, is);
    }

    private static void addSearch(String q, StringBuilder where, Map<String, Object> params) {
        if (q != null && !q.isBlank()) {
            where.append(" AND (p.search_vector @@ plainto_tsquery('english', :q) OR p.title ILIKE :qLike)");
            params.put("q", q.trim());
            params.put("qLike", "%" + q.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
    }

    private static String parseStatus(String status) {
        String s = status.toUpperCase(Locale.ROOT);
        if (!Set.of("DRAFT", "ACTIVE", "INACTIVE").contains(s)) {
            throw BusinessException.invalid("status", "INVALID_VALUE", "status must be DRAFT, ACTIVE or INACTIVE");
        }
        return ProductStatus.valueOf(s).name();
    }
}
