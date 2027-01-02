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
import com.texity.udgirfashion.merchant.entity.Merchant;
import com.texity.udgirfashion.merchant.repository.MerchantRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Builds what the APIs return. Customer queries apply the visibility rule (design doc §6). */
@Service
@Transactional(readOnly = true)
public class ProductViewService {

    private static final Map<String, Sort> FEED_SORTS = Map.of(
            "NEWEST", Sort.by("createdAt", "id").descending(),
            "PRICE_ASC", Sort.by("listPrice", "id"),
            "PRICE_DESC", Sort.by("listPrice").descending().and(Sort.by("id")),
            "POPULAR", Sort.by("soldCount", "id").descending(),
            "RATING", Sort.by("ratingAvg", "ratingCount", "id").descending());

    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final ProductImageRepository images;
    private final CategoryRepository categories;
    private final ProductCategoryStore extraCategories;
    private final ImageUrls urls;
    private final MerchantRepository merchants;

    public ProductViewService(ProductRepository products, ProductVariantRepository variants, ProductImageRepository images,
                              CategoryRepository categories, ProductCategoryStore extraCategories, ImageUrls urls,
                              MerchantRepository merchants) {
        this.products = products;
        this.variants = variants;
        this.images = images;
        this.categories = categories;
        this.extraCategories = extraCategories;
        this.urls = urls;
        this.merchants = merchants;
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
        ProductStatus wanted = status == null || status.isBlank() ? null : parseStatus(status);
        Page<ProductRepository.ListRow> found = products.findList(merchantId, wanted, blocked, searchText(q), searchPattern(q),
                pageOf(page, size, Sort.by("updatedAt", "id").descending()));
        List<ProductSummary> items = found.getContent().stream().map(row -> {
            Product p = row.product();
            return new ProductSummary(p.getId(), p.getMerchantId(), p.getTitle(), p.getStatus().name(), p.isBlocked(),
                    p.getCategoryId(), p.getListPrice(), p.getListMrp(), Boolean.TRUE.equals(p.getInStock()),
                    urls.url(p.getPrimaryImageKey()), row.variantCount().intValue(), row.totalStock().intValue(), p.getUpdatedAt());
        }).toList();
        return new PageResult<>(items, page, size, found.getTotalElements());
    }

    /** Customer feed and search. A category also matches its sub-categories and products listed there as extra. */
    public PageResult<ProductCard> feed(ProductFeedFilter f) {
        String sortName = f.sort() == null || f.sort().isBlank() ? "NEWEST" : f.sort().toUpperCase(Locale.ROOT);
        Sort sort = FEED_SORTS.get(sortName);
        if (sort == null) {
            throw BusinessException.invalid("sort", "INVALID_VALUE", "sort must be one of " + FEED_SORTS.keySet());
        }
        String brand = searchText(f.brand());
        Page<Product> found = products.findFeed(f.categoryId() != null, withSubCategories(f.categoryId()), brand,
                f.minPrice(), f.maxPrice(), Boolean.TRUE.equals(f.inStock()), searchText(f.q()), searchPattern(f.q()),
                pageOf(f.page(), f.size(), sort));
        List<ProductCard> items = found.getContent().stream()
                .map(p -> new ProductCard(p.getId(), p.getTitle(), p.getBrand(), p.getListPrice(), p.getListMrp(),
                        Boolean.TRUE.equals(p.getInStock()), urls.url(p.getPrimaryImageKey()), p.getRatingAvg(), p.getRatingCount()))
                .toList();
        return new PageResult<>(items, f.page(), f.size(), found.getTotalElements());
    }

    /** The customer product page. Hidden products are "not found". */
    public PublicProductView publicView(long productId) {
        Product p = products.findVisibleById(productId).orElseThrow(() -> BusinessException.notFound("Product"));
        Merchant merchant = merchants.findById(p.getMerchantId()).orElseThrow();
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
                p.getRatingAvg(), p.getRatingCount(),
                new PublicProductView.Seller(p.getMerchantId(), merchant.getStoreName()),
                new PublicProductView.ReturnPolicy(category.isReturnable(), category.getReturnWindowDays()),
                vs, is);
    }

    /** The category and everything below it. Empty when there is no category filter. */
    private Collection<Long> withSubCategories(Long categoryId) {
        if (categoryId == null) {
            return List.of();
        }
        Set<Long> all = new LinkedHashSet<>(List.of(categoryId));
        List<Long> level = List.of(categoryId);
        while (!level.isEmpty()) {
            level = categories.findChildIds(level).stream().filter(all::add).toList();
        }
        return all;
    }

    private static Pageable pageOf(int page, int size, Sort sort) {
        if ((long) page * size > Integer.MAX_VALUE) {
            throw BusinessException.invalid("page", "INVALID_VALUE", "page is too large");
        }
        return PageRequest.of(page, size, sort);
    }

    /** Empty text means "no filter" in the queries; PostgreSQL can't tell the type of a null text. */
    private static String searchText(String q) {
        return q == null ? "" : q.trim();
    }

    /** "contains" pattern for the title, with the LIKE wildcards in the user's text escaped by "!". */
    private static String searchPattern(String q) {
        String text = searchText(q);
        return text.isEmpty() ? "" : "%" + text.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private static ProductStatus parseStatus(String status) {
        String s = status.toUpperCase(Locale.ROOT);
        if (!Set.of("DRAFT", "ACTIVE", "INACTIVE").contains(s)) {
            throw BusinessException.invalid("status", "INVALID_VALUE", "status must be DRAFT, ACTIVE or INACTIVE");
        }
        return ProductStatus.valueOf(s);
    }
}
