package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.repository.ProductRepository;
import com.texity.udgirfashion.catalog.repository.ProductVariantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;

/**
 * Keeps product.list_price, list_mrp, in_stock and primary_image_key in line with variants and images.
 * Called in the same transaction as every price, stock, variant or image change (design doc LLD §5).
 */
@Service
public class ListingRefresher {

    private final ProductRepository products;
    private final ProductVariantRepository variants;

    public ListingRefresher(ProductRepository products, ProductVariantRepository variants) {
        this.products = products;
        this.variants = variants;
    }

    /** in_stock = some active variant has stock that isn't held for unpaid orders. */
    @Transactional
    public void refresh(Collection<Long> productIds) {
        if (!productIds.isEmpty()) {
            products.refreshListing(productIds);
        }
    }

    @Transactional
    public void refreshForVariants(Collection<Long> variantIds) {
        if (!variantIds.isEmpty()) {
            refresh(variants.findProductIds(variantIds));
        }
    }

    /** The main image is the first by sort order. */
    @Transactional
    public void refreshPrimaryImage(long productId) {
        products.refreshPrimaryImage(productId);
    }
}
