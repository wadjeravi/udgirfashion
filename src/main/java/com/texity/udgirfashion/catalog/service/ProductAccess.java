package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.entity.Product;
import com.texity.udgirfashion.catalog.repository.ProductRepository;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.merchant.service.MerchantQueryService;
import org.springframework.stereotype.Component;

/**
 * Loads a product the caller may touch. Admins can reach any product. Merchants only reach their own,
 * and someone else's product is reported as "not found" so its existence isn't revealed.
 */
@Component
public class ProductAccess {

    private final ProductRepository products;
    private final MerchantQueryService merchants;

    public ProductAccess(ProductRepository products, MerchantQueryService merchants) {
        this.products = products;
        this.merchants = merchants;
    }

    /** Writes also need the merchant's store to be ACTIVE. */
    public Product loadForWrite(CurrentUser user, long productId) {
        if (user.isAdmin()) {
            return products.findById(productId).orElseThrow(() -> BusinessException.notFound("Product"));
        }
        long merchantId = requireActiveMerchant(user);
        return products.findByIdAndMerchantId(productId, merchantId).orElseThrow(() -> BusinessException.notFound("Product"));
    }

    public Product loadForRead(CurrentUser user, long productId) {
        if (user.isAdmin()) {
            return products.findById(productId).orElseThrow(() -> BusinessException.notFound("Product"));
        }
        return products.findByIdAndMerchantId(productId, requireMerchant(user))
                .orElseThrow(() -> BusinessException.notFound("Product"));
    }

    public long requireActiveMerchant(CurrentUser user) {
        long merchantId = requireMerchant(user);
        merchants.requireActive(merchantId);
        return merchantId;
    }

    private static long requireMerchant(CurrentUser user) {
        if (!"MERCHANT".equals(user.role()) || user.merchantId() == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return user.merchantId();
    }
}
