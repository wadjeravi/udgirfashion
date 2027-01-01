package com.texity.udgirfashion.category;

import com.texity.udgirfashion.storage.ImageFolder;
import com.texity.udgirfashion.storage.ImageKitProperties;
import com.texity.udgirfashion.storage.ImageKitService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class CategoryService {

    private final CategoryRepository categories;
    private final ImageKitService imageKitService;
    private final ImageKitProperties imageKitProperties;

    public CategoryService(CategoryRepository categories, ImageKitService imageKitService,
                           ImageKitProperties imageKitProperties) {
        this.categories = categories;
        this.imageKitService = imageKitService;
        this.imageKitProperties = imageKitProperties;
    }

    public List<Category> listForHomePage() {
        return categories.findByParentIdIsNullAndActiveTrueOrderBySortOrderAscIdAsc();
    }

    public List<Category> listAll() {
        return categories.findAllByOrderBySortOrderAscIdAsc();
    }

    public Category create(String slug, CategoryDetails details, Long adminId) {
        Category category = new Category();
        category.setSlug(slug == null || slug.isBlank() ? slugFrom(details.name()) : slug);
        category.setCreatedBy(adminId);
        apply(category, details);
        try {
            return save(category, adminId);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A category with slug '" + category.getSlug() + "' already exists", e);
        }
    }

    public Category update(Long id, CategoryDetails details, Long adminId) {
        Category category = get(id);
        apply(category, details);
        return save(category, adminId);
    }

    public Category updateImage(Long id, MultipartFile file, Long adminId) {
        Category category = get(id);
        category.setImageKey(imageKitService.upload(file, ImageFolder.CATEGORIES, id).filePath());
        return save(category, adminId);
    }

    /** Null when the category has no picture; the app then shows its own. */
    public String imageUrl(Category category) {
        if (category.getImageKey() == null || !imageKitProperties.isConfigured()) {
            return null;
        }
        return imageKitService.url(category.getImageKey(), "w-300");
    }

    private Category get(Long id) {
        return categories.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
    }

    private Category save(Category category, Long adminId) {
        category.setUpdatedBy(adminId);
        category.setUpdatedAt(Instant.now());
        return categories.saveAndFlush(category);
    }

    private static void apply(Category category, CategoryDetails details) {
        category.setName(details.name().strip());
        category.setNameMr(details.nameMr() == null || details.nameMr().isBlank() ? null : details.nameMr().strip());
        category.setSortOrder(details.sortOrder());
        category.setActive(details.active());
    }

    private static String slugFrom(String name) {
        String slug = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (slug.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Enter the name in English letters, or send a slug");
        }
        return slug;
    }

    public record CategoryDetails(String name, String nameMr, int sortOrder, boolean active) {
    }
}
