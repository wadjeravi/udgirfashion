package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.entity.Product;
import com.texity.udgirfashion.catalog.entity.ProductVariant;
import com.texity.udgirfashion.catalog.service.CategoryRules.CategoryContext;
import com.texity.udgirfashion.common.api.ErrorDetail;
import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;

import java.util.ArrayList;
import java.util.List;

/**
 * What a product needs before customers can see it (design doc flow 7.3 and the Legal Metrology rules).
 * All problems are returned together so the merchant can fix them in one go.
 */
public final class PublishChecks {

    /** HSN chapter 33 = perfumes, cosmetics and toiletries, which must show net quantity. */
    private static final String COSMETICS_HSN_CHAPTER = "33";

    private PublishChecks() {
    }

    /** Checks on the product's own fields. Also run when an ACTIVE product is edited. */
    public static List<ErrorDetail> productLevel(Product p, CategoryContext ctx) {
        List<ErrorDetail> problems = new ArrayList<>();
        if (!ctx.category().isActive()) {
            problems.add(ErrorDetail.of("categoryId", "CATEGORY_INACTIVE", "The category is not active"));
        }
        ProductRules.attributes(ctx, p.getAttributes(), problems);
        if (ctx.category().isRequiresSizeChart() && !ProductRules.hasSizeChart(p.getSizeChart())) {
            problems.add(ErrorDetail.of("sizeChart", "SIZE_CHART_REQUIRED", "This category needs a size chart"));
        }
        if (p.getManufacturerInfo() == null || p.getManufacturerInfo().isBlank()) {
            problems.add(ErrorDetail.of("manufacturerInfo", "MANUFACTURER_INFO_REQUIRED",
                    "Manufacturer, packer or importer details are required by law"));
        }
        return problems;
    }

    public static List<ErrorDetail> all(Product p, CategoryContext ctx, List<ProductVariant> variants, long imageCount) {
        List<ErrorDetail> problems = productLevel(p, ctx);
        List<ProductVariant> active = variants.stream().filter(ProductVariant::isActive).toList();
        if (active.isEmpty()) {
            problems.add(ErrorDetail.of("variants", "NO_ACTIVE_VARIANT", "Add at least one active variant"));
        }
        if (p.getHsnCode().startsWith(COSMETICS_HSN_CHAPTER)) {
            for (ProductVariant v : active) {
                if (v.getNetQuantity() == null || v.getNetQuantity().isBlank()) {
                    problems.add(ErrorDetail.of("variants." + v.getSku() + ".netQuantity", "NET_QUANTITY_REQUIRED",
                            "Net quantity (e.g. 50 ml) is required by law for cosmetics"));
                }
            }
        }
        if (imageCount == 0) {
            problems.add(ErrorDetail.of("images", "NO_IMAGE", "Add at least one image"));
        }
        return problems;
    }

    public static void throwIfAny(List<ErrorDetail> problems) {
        if (!problems.isEmpty()) {
            throw new BusinessException(ErrorCode.PUBLISH_CHECKS_FAILED, null, problems);
        }
    }
}
