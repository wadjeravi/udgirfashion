package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.dto.MerchantProductView;
import com.texity.udgirfashion.catalog.dto.ProductRequest;
import com.texity.udgirfashion.catalog.entity.Product;
import com.texity.udgirfashion.catalog.entity.ProductStatus;
import com.texity.udgirfashion.catalog.repository.CategoryRepository;
import com.texity.udgirfashion.catalog.repository.ProductImageRepository;
import com.texity.udgirfashion.catalog.repository.ProductRepository;
import com.texity.udgirfashion.catalog.repository.ProductVariantRepository;
import com.texity.udgirfashion.catalog.service.CategoryRules.CategoryContext;
import com.texity.udgirfashion.catalog.service.ProductAuditService.ChangeType;
import com.texity.udgirfashion.catalog.service.ProductAuditService.EntityType;
import com.texity.udgirfashion.common.api.ErrorDetail;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import com.texity.udgirfashion.common.security.CurrentUser;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ProductService {

    private static final int MAX_SLUG_TRIES = 200;

    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final ProductImageRepository images;
    private final CategoryRepository categoryRepo;
    private final CategoryRules categories;
    private final ProductAccess access;
    private final ProductCategoryStore extraCategories;
    private final ProductAuditService audit;
    private final ProductViewService views;
    private final EntityManager em;

    public ProductService(ProductRepository products, ProductVariantRepository variants, ProductImageRepository images,
                          CategoryRepository categoryRepo, CategoryRules categories, ProductAccess access,
                          ProductCategoryStore extraCategories, ProductAuditService audit, ProductViewService views,
                          EntityManager em) {
        this.products = products;
        this.variants = variants;
        this.images = images;
        this.categoryRepo = categoryRepo;
        this.categories = categories;
        this.access = access;
        this.extraCategories = extraCategories;
        this.audit = audit;
        this.views = views;
        this.em = em;
    }

    @Transactional(readOnly = true)
    public MerchantProductView get(CurrentUser user, long productId) {
        return views.merchantView(access.loadForRead(user, productId).getId());
    }

    /** New products start as DRAFT and are hidden until published. */
    @Transactional
    public MerchantProductView create(CurrentUser user, ProductRequest req) {
        long merchantId = access.requireActiveMerchant(user);
        List<ErrorDetail> errors = new ArrayList<>();
        CategoryContext ctx = activeCategory(req.categoryId());
        Map<String, Object> attributes = ProductRules.attributes(ctx, req.attributes(), errors);
        ProductRules.sizeChart(ctx, req.sizeChart(), errors);
        List<Long> extra = extraCategories(req.extraCategoryIds(), req.categoryId(), errors);
        if (!errors.isEmpty()) {
            throw BusinessException.invalid(errors);
        }
        Product p = new Product();
        p.setMerchantId(merchantId);
        apply(p, req, attributes);
        p.setSlug(uniqueSlug(merchantId, req.title()));
        p.setStatus(ProductStatus.DRAFT);
        products.saveAndFlush(p);
        extraCategories.replace(p.getId(), extra, user.userId());
        audit.record(p.getId(), EntityType.PRODUCT, p.getId(), ChangeType.CREATE, null, snapshot(p), user);
        return reload(p.getId());
    }

    /** Merchants edit their own products; admins any product (audited either way). */
    @Transactional
    public MerchantProductView update(CurrentUser user, long productId, ProductRequest req) {
        Product p = access.loadForWrite(user, productId);
        if (req.version() == null) {
            throw BusinessException.invalid("version", "VERSION_REQUIRED", "Send the version you last read");
        }
        if (!req.version().equals(p.getVersion())) {
            throw new BusinessException(ErrorCode.CONCURRENT_UPDATE);
        }
        boolean categoryChanged = !p.getCategoryId().equals(req.categoryId());
        if (categoryChanged && variants.countByProductId(productId) > 0) {
            throw BusinessException.invalid("categoryId", "CATEGORY_LOCKED", "The category can't change after variants are added");
        }
        CategoryContext ctx = categoryChanged ? activeCategory(req.categoryId())
                : categories.load(req.categoryId()).orElseThrow(() -> BusinessException.notFound("Category"));
        List<ErrorDetail> errors = new ArrayList<>();
        Map<String, Object> attributes = ProductRules.attributes(ctx, req.attributes(), errors);
        ProductRules.sizeChart(ctx, req.sizeChart(), errors);
        List<Long> extra = extraCategories(req.extraCategoryIds(), req.categoryId(), errors);
        if (!errors.isEmpty()) {
            throw BusinessException.invalid(errors);
        }
        Map<String, Object> before = snapshot(p);
        apply(p, req, attributes);
        if (p.getStatus() == ProductStatus.ACTIVE) {
            PublishChecks.throwIfAny(PublishChecks.productLevel(p, ctx));
        }
        products.saveAndFlush(p);
        extraCategories.replace(productId, extra, user.userId());
        audit.record(productId, EntityType.PRODUCT, productId, ChangeType.UPDATE, before, snapshot(p), user);
        return reload(productId);
    }

    /** DRAFT/INACTIVE → ACTIVE runs the publish checks. ACTIVE → INACTIVE hides it. Nothing goes back to DRAFT. */
    @Transactional
    public MerchantProductView changeStatus(CurrentUser user, long productId, ProductStatus target) {
        Product p = access.loadForWrite(user, productId);
        ProductStatus current = p.getStatus();
        if (current == target) {
            return reload(productId);
        }
        if (target == ProductStatus.DRAFT || (target == ProductStatus.INACTIVE && current != ProductStatus.ACTIVE)) {
            throw new BusinessException(ErrorCode.INVALID_STATUS_TRANSITION, current + " → " + target + " is not allowed");
        }
        if (target == ProductStatus.ACTIVE) {
            CategoryContext ctx = categories.load(p.getCategoryId()).orElseThrow(() -> BusinessException.notFound("Category"));
            PublishChecks.throwIfAny(PublishChecks.all(p, ctx, variants.findByProductIdOrderByIdAsc(productId),
                    images.countByProductId(productId)));
        }
        p.setStatus(target);
        products.saveAndFlush(p);
        audit.record(productId, EntityType.PRODUCT, productId, ChangeType.STATUS,
                Map.of("status", current.name()), Map.of("status", target.name()), user);
        return reload(productId);
    }

    /** Admin only. A blocked product stays hidden whatever its status, until unblocked. */
    @Transactional
    public MerchantProductView setBlocked(CurrentUser admin, long productId, boolean blocked, String reason) {
        Product p = products.findById(productId).orElseThrow(() -> BusinessException.notFound("Product"));
        if (p.isBlocked() == blocked) {
            return reload(productId);
        }
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("blocked", p.isBlocked());
        before.put("blockedReason", p.getBlockedReason());
        p.setBlocked(blocked);
        p.setBlockedReason(blocked ? reason.trim() : null);
        products.saveAndFlush(p);
        Map<String, Object> after = new LinkedHashMap<>();
        after.put("blocked", blocked);
        after.put("blockedReason", p.getBlockedReason());
        audit.record(productId, EntityType.PRODUCT, productId, blocked ? ChangeType.BLOCK : ChangeType.UNBLOCK, before, after, admin);
        return reload(productId);
    }

    private CategoryContext activeCategory(Long categoryId) {
        return categories.load(categoryId)
                .filter(c -> c.category().isActive())
                .orElseThrow(() -> BusinessException.invalid("categoryId", "CATEGORY_NOT_FOUND", "Category not found or not active"));
    }

    private List<Long> extraCategories(List<Long> ids, Long mainCategoryId, List<ErrorDetail> errors) {
        if (ids == null) {
            return List.of();
        }
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id != null && !id.equals(mainCategoryId)) {
                unique.add(id);
            }
        }
        for (Long id : unique) {
            if (!categoryRepo.existsById(id)) {
                errors.add(ErrorDetail.of("extraCategoryIds", "CATEGORY_NOT_FOUND", "Category " + id + " not found"));
            }
        }
        return List.copyOf(unique);
    }

    private static void apply(Product p, ProductRequest req, Map<String, Object> attributes) {
        p.setCategoryId(req.categoryId());
        p.setTitle(req.title().trim());
        p.setDescription(blankToNull(req.description()));
        p.setBrand(blankToNull(req.brand()));
        p.setHsnCode(req.hsnCode());
        p.setAttributes(attributes);
        p.setSizeChart(req.sizeChart() == null || req.sizeChart().isEmpty() ? null : req.sizeChart());
        p.setCountryOfOrigin(req.countryOfOrigin() == null || req.countryOfOrigin().isBlank() ? "India" : req.countryOfOrigin().trim());
        p.setManufacturerInfo(blankToNull(req.manufacturerInfo()));
    }

    private String uniqueSlug(long merchantId, String title) {
        String base = Slugs.slugify(title);
        String candidate = base;
        for (int n = 2; n <= MAX_SLUG_TRIES && products.existsByMerchantIdAndSlug(merchantId, candidate); n++) {
            candidate = base + "-" + n;
        }
        if (products.existsByMerchantIdAndSlug(merchantId, candidate)) {
            candidate = base + "-" + UUID.randomUUID().toString().substring(0, 8);
        }
        return candidate;
    }

    static Map<String, Object> snapshot(Product p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("categoryId", p.getCategoryId());
        m.put("title", p.getTitle());
        m.put("description", p.getDescription());
        m.put("brand", p.getBrand());
        m.put("hsnCode", p.getHsnCode());
        m.put("attributes", p.getAttributes());
        m.put("sizeChart", p.getSizeChart());
        m.put("countryOfOrigin", p.getCountryOfOrigin());
        m.put("manufacturerInfo", p.getManufacturerInfo());
        m.put("status", p.getStatus() == null ? null : p.getStatus().name());
        return m;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** Native SQL changed listing fields, so drop cached entities before building the response. */
    private MerchantProductView reload(long productId) {
        em.flush();
        em.clear();
        return views.merchantView(productId);
    }
}
