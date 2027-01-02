package com.texity.udgirfashion.catalog.controller;

import com.texity.udgirfashion.catalog.dto.ProductCard;
import com.texity.udgirfashion.catalog.dto.ProductFeedFilter;
import com.texity.udgirfashion.catalog.dto.PublicProductView;
import com.texity.udgirfashion.catalog.service.ProductViewService;
import com.texity.udgirfashion.common.api.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/** Public catalog: no login. Only products passing the visibility rule are returned. */
@Validated
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductViewService views;

    public ProductController(ProductViewService views) {
        this.views = views;
    }

    @GetMapping
    public ApiResponse<List<ProductCard>> feed(@RequestParam(required = false) Long categoryId,
                                               @RequestParam(required = false) String q,
                                               @RequestParam(required = false) String brand,
                                               @RequestParam(required = false) BigDecimal minPrice,
                                               @RequestParam(required = false) BigDecimal maxPrice,
                                               @RequestParam(required = false) Boolean inStock,
                                               @RequestParam(required = false) String sort,
                                               @RequestParam(defaultValue = "0") @Min(0) int page,
                                               @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return ApiResponse.page(views.feed(new ProductFeedFilter(categoryId, q, brand, minPrice, maxPrice, inStock, sort, page, size)));
    }

    @GetMapping("/{id}")
    public ApiResponse<PublicProductView> get(@PathVariable long id) {
        return ApiResponse.ok(views.publicView(id));
    }
}
