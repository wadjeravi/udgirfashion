package com.texity.udgirfashion.category;

import com.texity.udgirfashion.category.CategoryService.CategoryDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** AdminCheckInterceptor lets a request in only if its adminId param belongs to an active admin. */
@RestController
@RequestMapping("/api/admin/categories")
@Tag(name = "Admin: categories", description = "Every call needs adminId: the id returned by POST /api/auth/admin/login")
public class AdminCategoryController {

    private static final String ADMIN_ID_HELP = "Id of the admin making the change";

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Operation(summary = "All categories, including hidden ones")
    @GetMapping
    public List<AdminCategoryResponse> list(@Parameter(description = ADMIN_ID_HELP) @RequestParam Long adminId) {
        return categoryService.listAll().stream().map(this::toResponse).toList();
    }

    @Operation(summary = "Add a category")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminCategoryResponse create(@Valid @RequestBody CreateCategoryRequest request,
                                        @Parameter(description = ADMIN_ID_HELP) @RequestParam Long adminId) {
        CategoryDetails details = new CategoryDetails(request.name(), request.nameMr(), request.sortOrder(), true);
        return toResponse(categoryService.create(request.slug(), details, adminId));
    }

    @Operation(summary = "Edit a category", description = "Send active = false to hide it from the app.")
    @PutMapping("/{id}")
    public AdminCategoryResponse update(@PathVariable Long id, @Valid @RequestBody UpdateCategoryRequest request,
                                        @Parameter(description = ADMIN_ID_HELP) @RequestParam Long adminId) {
        CategoryDetails details = new CategoryDetails(
                request.name(), request.nameMr(), request.sortOrder(), request.active());
        return toResponse(categoryService.update(id, details, adminId));
    }

    @Operation(summary = "Set the category picture", description = "JPEG, PNG or WebP. Needs ImageKit to be set up.")
    @PostMapping(path = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AdminCategoryResponse updateImage(@PathVariable Long id, @RequestPart("file") MultipartFile file,
                                             @Parameter(description = ADMIN_ID_HELP) @RequestParam Long adminId) {
        return toResponse(categoryService.updateImage(id, file, adminId));
    }

    private AdminCategoryResponse toResponse(Category c) {
        return new AdminCategoryResponse(c.getId(), c.getSlug(), c.getName(), c.getNameMr(),
                categoryService.imageUrl(c), c.getSortOrder(), c.isActive());
    }

    public record CreateCategoryRequest(
            @Schema(example = "Footwear") @NotBlank @Size(max = 80) String name,
            @Schema(example = "चप्पल व बूट") @Size(max = 80) String nameMr,
            @Schema(example = "footwear", description = "Optional: made from the name if left out. Cannot be changed.")
            @Size(max = 100) @Pattern(regexp = "([a-z0-9]+(-[a-z0-9]+)*)?",
                    message = "use only small letters, digits and single dashes") String slug,
            @Schema(example = "100", description = "Smaller numbers come first") @NotNull Integer sortOrder) {
    }

    public record UpdateCategoryRequest(
            @Schema(example = "Footwear") @NotBlank @Size(max = 80) String name,
            @Schema(example = "चप्पल व बूट") @Size(max = 80) String nameMr,
            @Schema(example = "100", description = "Smaller numbers come first") @NotNull Integer sortOrder,
            @Schema(example = "true", description = "false hides the category from the app") @NotNull Boolean active) {
    }

    public record AdminCategoryResponse(Long id, String slug, String name, String nameMr, String imageUrl,
                                        int sortOrder, boolean active) {
    }
}
