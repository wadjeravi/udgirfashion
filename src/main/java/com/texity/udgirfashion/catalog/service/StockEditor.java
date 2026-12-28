package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.entity.ProductVariant;
import com.texity.udgirfashion.catalog.repository.ProductVariantRepository;
import com.texity.udgirfashion.catalog.service.ProductAuditService.ChangeType;
import com.texity.udgirfashion.catalog.service.ProductAuditService.EntityType;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.inventory.service.InventoryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** One bulk row: find the merchant's SKU, then change price and/or stock. */
@Service
public class StockEditor {

    private final ProductVariantRepository variants;
    private final InventoryService inventory;
    private final ListingRefresher listings;
    private final ProductAuditService audit;

    public StockEditor(ProductVariantRepository variants, InventoryService inventory, ListingRefresher listings,
                       ProductAuditService audit) {
        this.variants = variants;
        this.inventory = inventory;
        this.listings = listings;
        this.audit = audit;
    }

    /** Returns false when nothing needed to change. Another merchant's SKU is "not found". */
    @Transactional
    public boolean setBySku(CurrentUser user, long merchantId, String sku, int stockQty, BigDecimal sellingPrice) {
        ProductVariant v = variants.findByMerchantIdAndSkuIgnoreCase(merchantId, sku)
                .orElseThrow(() -> BusinessException.notFound("SKU " + sku));
        boolean changed = false;
        if (sellingPrice != null && sellingPrice.compareTo(v.getSellingPrice()) != 0) {
            if (sellingPrice.compareTo(v.getMrp()) > 0) {
                throw BusinessException.invalid("sellingPrice", "PRICE_ABOVE_MRP", "Selling price can't be more than MRP (" + v.getMrp() + ")");
            }
            audit.record(v.getProductId(), EntityType.VARIANT, v.getId(), ChangeType.UPDATE,
                    Map.of("sellingPrice", v.getSellingPrice()), Map.of("sellingPrice", sellingPrice), user);
            v.setSellingPrice(sellingPrice);
            variants.saveAndFlush(v);
            changed = true;
        }
        if (stockQty != v.getStockQty()) {
            int before = inventory.setStock(v.getId(), stockQty, user.userId());
            audit.record(v.getProductId(), EntityType.VARIANT, v.getId(), ChangeType.STOCK,
                    Map.of("stockQty", before), Map.of("stockQty", stockQty), user);
            changed = true;
        }
        if (changed) {
            listings.refresh(List.of(v.getProductId()));
        }
        return changed;
    }
}
