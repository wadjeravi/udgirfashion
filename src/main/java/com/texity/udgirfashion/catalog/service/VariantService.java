package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.dto.MerchantProductView;
import com.texity.udgirfashion.catalog.dto.VariantRequest;
import com.texity.udgirfashion.catalog.dto.VariantUpdateRequest;
import com.texity.udgirfashion.catalog.entity.Product;
import com.texity.udgirfashion.catalog.entity.ProductVariant;
import com.texity.udgirfashion.catalog.repository.ProductVariantRepository;
import com.texity.udgirfashion.catalog.service.CategoryRules.CategoryContext;
import com.texity.udgirfashion.catalog.service.ProductAuditService.ChangeType;
import com.texity.udgirfashion.catalog.service.ProductAuditService.EntityType;
import com.texity.udgirfashion.common.api.ErrorDetail;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.inventory.service.InventoryService;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class VariantService {

    private final ProductVariantRepository variants;
    private final ProductAccess access;
    private final CategoryRules categories;
    private final InventoryService inventory;
    private final ListingRefresher listings;
    private final ProductAuditService audit;
    private final ProductViewService views;
    private final EntityManager em;

    public VariantService(ProductVariantRepository variants, ProductAccess access, CategoryRules categories,
                          InventoryService inventory, ListingRefresher listings, ProductAuditService audit,
                          ProductViewService views, EntityManager em) {
        this.variants = variants;
        this.access = access;
        this.categories = categories;
        this.inventory = inventory;
        this.listings = listings;
        this.audit = audit;
        this.views = views;
        this.em = em;
    }

    /** Adds several variants at once. All are saved, or none (every problem is reported together). */
    @Transactional
    public MerchantProductView add(CurrentUser user, long productId, List<VariantRequest> requests) {
        Product p = access.loadForWrite(user, productId);
        CategoryContext ctx = categories.load(p.getCategoryId()).orElseThrow(() -> BusinessException.notFound("Category"));
        Set<String> optionKeys = new HashSet<>();
        variants.findByProductIdOrderByIdAsc(productId).forEach(v -> optionKeys.add(ProductRules.optionKey(v.getOptions())));
        Set<String> skus = new HashSet<>();
        List<ErrorDetail> invalid = new ArrayList<>();
        List<ErrorDetail> duplicateSku = new ArrayList<>();
        List<ErrorDetail> duplicateVariant = new ArrayList<>();
        List<ProductVariant> toSave = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            VariantRequest r = requests.get(i);
            String field = "variants[" + i + "]";
            int problemsBefore = invalid.size();
            Map<String, String> options = ProductRules.options(ctx, r.options(), field + ".options", invalid);
            if (r.sellingPrice().compareTo(r.mrp()) > 0) {
                invalid.add(ErrorDetail.of(field + ".sellingPrice", "PRICE_ABOVE_MRP", "Selling price can't be more than MRP"));
            }
            String sku = r.sku().trim();
            if (!skus.add(sku.toLowerCase(Locale.ROOT)) || variants.existsByMerchantIdAndSkuIgnoreCase(p.getMerchantId(), sku)) {
                duplicateSku.add(ErrorDetail.of(field + ".sku", "DUPLICATE_SKU", sku + " is already used in your store"));
            }
            if (invalid.size() == problemsBefore && !optionKeys.add(ProductRules.optionKey(options))) {
                duplicateVariant.add(ErrorDetail.of(field + ".options", "DUPLICATE_VARIANT", "A variant with " + options + " already exists"));
            }
            ProductVariant v = new ProductVariant();
            v.setProductId(productId);
            v.setMerchantId(p.getMerchantId());
            v.setSku(sku);
            v.setOptions(options);
            v.setMrp(r.mrp());
            v.setSellingPrice(r.sellingPrice());
            v.setStockQty(r.stockQty());
            v.setReservedQty(0);
            v.setWeightGrams(r.weightGrams());
            v.setNetQuantity(blankToNull(r.netQuantity()));
            v.setBarcode(blankToNull(r.barcode()));
            v.setActive(true);
            toSave.add(v);
        }
        List<ErrorDetail> all = new ArrayList<>(invalid);
        all.addAll(duplicateSku);
        all.addAll(duplicateVariant);
        if (!invalid.isEmpty()) {
            throw BusinessException.invalid(all);
        }
        if (!duplicateSku.isEmpty()) {
            throw new BusinessException(ErrorCode.DUPLICATE_SKU, null, all);
        }
        if (!duplicateVariant.isEmpty()) {
            throw new BusinessException(ErrorCode.DUPLICATE_VARIANT, null, all);
        }
        variants.saveAllAndFlush(toSave);
        listings.refresh(List.of(productId));
        for (ProductVariant v : toSave) {
            audit.record(productId, EntityType.VARIANT, v.getId(), ChangeType.CREATE, null, snapshot(v), user);
        }
        return reload(productId);
    }

    /** Changes only the fields sent. Stock goes through InventoryService so held stock is respected. */
    @Transactional
    public MerchantProductView update(CurrentUser user, long productId, long variantId, VariantUpdateRequest req) {
        access.loadForWrite(user, productId);
        ProductVariant v = variants.findByIdAndProductId(variantId, productId).orElseThrow(() -> BusinessException.notFound("Variant"));
        if (!req.version().equals(v.getVersion())) {
            throw new BusinessException(ErrorCode.CONCURRENT_UPDATE);
        }
        BigDecimal mrp = req.mrp() == null ? v.getMrp() : req.mrp();
        BigDecimal price = req.sellingPrice() == null ? v.getSellingPrice() : req.sellingPrice();
        if (price.compareTo(mrp) > 0) {
            throw BusinessException.invalid("sellingPrice", "PRICE_ABOVE_MRP", "Selling price can't be more than MRP");
        }
        Map<String, Object> before = new LinkedHashMap<>();
        Map<String, Object> after = new LinkedHashMap<>();
        if (mrp.compareTo(v.getMrp()) != 0) {
            change(before, after, "mrp", v.getMrp(), mrp);
            v.setMrp(mrp);
        }
        if (price.compareTo(v.getSellingPrice()) != 0) {
            change(before, after, "sellingPrice", v.getSellingPrice(), price);
            v.setSellingPrice(price);
        }
        if (req.weightGrams() != null && !req.weightGrams().equals(v.getWeightGrams())) {
            change(before, after, "weightGrams", v.getWeightGrams(), req.weightGrams());
            v.setWeightGrams(req.weightGrams());
        }
        if (req.netQuantity() != null && !Objects.equals(blankToNull(req.netQuantity()), v.getNetQuantity())) {
            change(before, after, "netQuantity", v.getNetQuantity(), blankToNull(req.netQuantity()));
            v.setNetQuantity(blankToNull(req.netQuantity()));
        }
        if (req.barcode() != null && !Objects.equals(blankToNull(req.barcode()), v.getBarcode())) {
            change(before, after, "barcode", v.getBarcode(), blankToNull(req.barcode()));
            v.setBarcode(blankToNull(req.barcode()));
        }
        if (req.active() != null && req.active() != v.isActive()) {
            change(before, after, "active", v.isActive(), req.active());
            v.setActive(req.active());
        }
        if (!after.isEmpty()) {
            variants.saveAndFlush(v);
            audit.record(productId, EntityType.VARIANT, variantId, ChangeType.UPDATE, before, after, user);
        }
        if (req.stockQty() != null && !req.stockQty().equals(v.getStockQty())) {
            int oldStock = inventory.setStock(variantId, req.stockQty(), user.userId());
            audit.record(productId, EntityType.VARIANT, variantId, ChangeType.STOCK,
                    Map.of("stockQty", oldStock), Map.of("stockQty", req.stockQty()), user);
        }
        listings.refresh(List.of(productId));
        return reload(productId);
    }

    private static void change(Map<String, Object> before, Map<String, Object> after, String field, Object oldValue, Object newValue) {
        before.put(field, oldValue);
        after.put(field, newValue);
    }

    static Map<String, Object> snapshot(ProductVariant v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sku", v.getSku());
        m.put("options", v.getOptions());
        m.put("mrp", v.getMrp());
        m.put("sellingPrice", v.getSellingPrice());
        m.put("stockQty", v.getStockQty());
        m.put("weightGrams", v.getWeightGrams());
        m.put("netQuantity", v.getNetQuantity());
        return m;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private MerchantProductView reload(long productId) {
        em.flush();
        em.clear();
        return views.merchantView(productId);
    }
}
