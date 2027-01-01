package com.texity.udgirfashion.category;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@Tag(name = "Categories", description = "Public list used by the app's home page")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Operation(summary = "Active main categories, in display order")
    @GetMapping
    public List<CategoryResponse> list() {
        return categoryService.listForHomePage().stream()
                .map(c -> new CategoryResponse(c.getSlug(), c.getName(), c.getNameMr(), categoryService.imageUrl(c)))
                .toList();
    }

    public record CategoryResponse(String slug, String name, String nameMr, String imageUrl) {
    }
}
