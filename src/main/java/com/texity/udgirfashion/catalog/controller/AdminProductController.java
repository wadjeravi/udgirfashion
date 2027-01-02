package com.texity.udgirfashion.catalog.controller;

import com.texity.udgirfashion.catalog.dto.BlockRequest;
import com.texity.udgirfashion.catalog.dto.MerchantProductView;
import com.texity.udgirfashion.catalog.dto.ProductRequest;
import com.texity.udgirfashion.catalog.dto.ProductSummary;
import com.texity.udgirfashion.catalog.service.ProductService;
import com.texity.udgirfashion.catalog.service.ProductViewService;
import com.texity.udgirfashion.common.api.ApiResponse;
import com.texity.udgirfashion.common.security.CurrentUserProvider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Product moderation. Every change is written to product_audit. */
@Validated
@RestController
@RequestMapping("/api/admin/products")
public class AdminProductController {

    private final ProductService products;
    private final ProductViewService views;
    private final CurrentUserProvider users;

    public AdminProductController(ProductService products, ProductViewService views, CurrentUserProvider users) {
        this.products = products;
        this.views = views;
        this.users = users;
    }

    @GetMapping
    public ApiResponse<List<ProductSummary>> list(@RequestParam(required = false) String status,
                                                  @RequestParam(required = false) Long merchantId,
                                                  @RequestParam(required = false) Boolean blocked,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(defaultValue = "0") @Min(0) int page,
                                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.page(views.list(merchantId, status, blocked, q, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<MerchantProductView> get(@PathVariable long id) {
        return ApiResponse.ok(products.get(users.get(), id));
    }

    @PutMapping("/{id}")
    public ApiResponse<MerchantProductView> update(@PathVariable long id, @Valid @RequestBody ProductRequest req) {
        return ApiResponse.ok(products.update(users.get(), id, req));
    }

    @PostMapping("/{id}/block")
    public ApiResponse<MerchantProductView> block(@PathVariable long id, @Valid @RequestBody BlockRequest req) {
        return ApiResponse.ok(products.setBlocked(users.get(), id, true, req.reason()));
    }

    @PostMapping("/{id}/unblock")
    public ApiResponse<MerchantProductView> unblock(@PathVariable long id) {
        return ApiResponse.ok(products.setBlocked(users.get(), id, false, null));
    }
}
