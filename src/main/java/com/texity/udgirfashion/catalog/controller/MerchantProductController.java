package com.texity.udgirfashion.catalog.controller;

import com.texity.udgirfashion.catalog.dto.ImageOrderRequest;
import com.texity.udgirfashion.catalog.dto.ImageRequest;
import com.texity.udgirfashion.catalog.dto.MerchantProductView;
import com.texity.udgirfashion.catalog.dto.ProductRequest;
import com.texity.udgirfashion.catalog.dto.ProductSummary;
import com.texity.udgirfashion.catalog.dto.StatusRequest;
import com.texity.udgirfashion.catalog.dto.VariantUpdateRequest;
import com.texity.udgirfashion.catalog.dto.VariantsRequest;
import com.texity.udgirfashion.catalog.service.ProductImageService;
import com.texity.udgirfashion.catalog.service.ProductService;
import com.texity.udgirfashion.catalog.service.ProductViewService;
import com.texity.udgirfashion.catalog.service.VariantService;
import com.texity.udgirfashion.common.api.ApiResponse;
import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.common.security.CurrentUserProvider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** A merchant's own products. Every call is limited to the store in the caller's token. */
@Validated
@RestController
@RequestMapping("/api/merchants/me/products")
public class MerchantProductController {

    private final ProductService products;
    private final VariantService variants;
    private final ProductImageService images;
    private final ProductViewService views;
    private final CurrentUserProvider users;

    public MerchantProductController(ProductService products, VariantService variants, ProductImageService images,
                                     ProductViewService views, CurrentUserProvider users) {
        this.products = products;
        this.variants = variants;
        this.images = images;
        this.views = views;
        this.users = users;
    }

    @GetMapping
    public ApiResponse<List<ProductSummary>> list(@RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(defaultValue = "0") @Min(0) int page,
                                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        CurrentUser user = users.requireMerchant();
        return ApiResponse.page(views.list(user.merchantId(), status, null, q, page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MerchantProductView> create(@Valid @RequestBody ProductRequest req) {
        return ApiResponse.ok(products.create(users.requireMerchant(), req));
    }

    @GetMapping("/{id}")
    public ApiResponse<MerchantProductView> get(@PathVariable long id) {
        return ApiResponse.ok(products.get(users.requireMerchant(), id));
    }

    @PutMapping("/{id}")
    public ApiResponse<MerchantProductView> update(@PathVariable long id, @Valid @RequestBody ProductRequest req) {
        return ApiResponse.ok(products.update(users.requireMerchant(), id, req));
    }

    @PostMapping("/{id}/status")
    public ApiResponse<MerchantProductView> status(@PathVariable long id, @Valid @RequestBody StatusRequest req) {
        return ApiResponse.ok(products.changeStatus(users.requireMerchant(), id, req.status()));
    }

    @PostMapping("/{id}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MerchantProductView> addVariants(@PathVariable long id, @Valid @RequestBody VariantsRequest req) {
        return ApiResponse.ok(variants.add(users.requireMerchant(), id, req.variants()));
    }

    @PutMapping("/{id}/variants/{variantId}")
    public ApiResponse<MerchantProductView> updateVariant(@PathVariable long id, @PathVariable long variantId,
                                                          @Valid @RequestBody VariantUpdateRequest req) {
        return ApiResponse.ok(variants.update(users.requireMerchant(), id, variantId, req));
    }

    @PostMapping("/{id}/images")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MerchantProductView> addImage(@PathVariable long id, @Valid @RequestBody ImageRequest req) {
        return ApiResponse.ok(images.add(users.requireMerchant(), id, req));
    }

    @PutMapping("/{id}/images/order")
    public ApiResponse<MerchantProductView> reorderImages(@PathVariable long id, @Valid @RequestBody ImageOrderRequest req) {
        return ApiResponse.ok(images.reorder(users.requireMerchant(), id, req.imageIds()));
    }

    @DeleteMapping("/{id}/images/{imageId}")
    public ApiResponse<MerchantProductView> deleteImage(@PathVariable long id, @PathVariable long imageId) {
        return ApiResponse.ok(images.delete(users.requireMerchant(), id, imageId));
    }
}
