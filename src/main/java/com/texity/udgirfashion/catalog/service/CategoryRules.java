package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.entity.Category;
import com.texity.udgirfashion.catalog.entity.CategoryAttribute;
import com.texity.udgirfashion.catalog.repository.CategoryAttributeRepository;
import com.texity.udgirfashion.catalog.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A category with the attributes it defines plus those inherited from its parents (child wins on the same code). */
@Service
@Transactional(readOnly = true)
public class CategoryRules {

    private static final int MAX_DEPTH = 10;

    public record AttributeDef(String code, String label, boolean variantAxis, boolean required, List<String> allowedValues) {
    }

    public record CategoryContext(Category category, List<AttributeDef> attributes) {

        public List<AttributeDef> axes() {
            return attributes.stream().filter(AttributeDef::variantAxis).toList();
        }

        public List<AttributeDef> descriptive() {
            return attributes.stream().filter(a -> !a.variantAxis()).toList();
        }
    }

    private final CategoryRepository categories;
    private final CategoryAttributeRepository attributes;

    public CategoryRules(CategoryRepository categories, CategoryAttributeRepository attributes) {
        this.categories = categories;
        this.attributes = attributes;
    }

    public Optional<CategoryContext> load(long categoryId) {
        Optional<Category> leaf = categories.findById(categoryId);
        if (leaf.isEmpty()) {
            return Optional.empty();
        }
        List<Long> chain = new ArrayList<>();
        Category current = leaf.get();
        while (current != null && chain.size() < MAX_DEPTH && !chain.contains(current.getId())) {
            chain.add(current.getId());
            current = current.getParentId() == null ? null : categories.findById(current.getParentId()).orElse(null);
        }
        Collections.reverse(chain); // root first, so the leaf's definitions overwrite its parents'
        Map<Long, Integer> depth = new LinkedHashMap<>();
        for (int i = 0; i < chain.size(); i++) {
            depth.put(chain.get(i), i);
        }
        Map<String, CategoryAttribute> byCode = new LinkedHashMap<>();
        attributes.findByCategoryIdIn(chain).stream()
                .sorted(Comparator.comparing((CategoryAttribute a) -> depth.get(a.getCategoryId())))
                .forEach(a -> byCode.put(a.getCode(), a));
        List<AttributeDef> defs = byCode.values().stream()
                .sorted(Comparator.comparingInt(CategoryAttribute::getSortOrder).thenComparing(CategoryAttribute::getCode))
                .map(a -> new AttributeDef(a.getCode(), a.getLabel(), a.isVariantAxis(), a.isRequired(),
                        a.getAllowedValues() == null ? null : List.copyOf(a.getAllowedValues())))
                .toList();
        return Optional.of(new CategoryContext(leaf.get(), defs));
    }
}
