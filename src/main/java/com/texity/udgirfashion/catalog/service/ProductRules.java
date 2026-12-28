package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.service.CategoryRules.AttributeDef;
import com.texity.udgirfashion.catalog.service.CategoryRules.CategoryContext;
import com.texity.udgirfashion.common.api.ErrorDetail;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Checks product attributes and variant options against the category's attribute definitions. */
public final class ProductRules {

    private static final int MAX_VALUE_LENGTH = 100;

    private ProductRules() {
    }

    /**
     * Descriptive attributes (fabric, fit...): only codes the category defines, values from its allowed list,
     * and every required one present. Returns the cleaned map; problems are added to errors.
     */
    public static Map<String, Object> attributes(CategoryContext ctx, Map<String, Object> input, List<ErrorDetail> errors) {
        Map<String, AttributeDef> defs = byCode(ctx.descriptive());
        Map<String, AttributeDef> axes = byCode(ctx.axes());
        Map<String, Object> clean = new LinkedHashMap<>();
        if (input != null) {
            input.forEach((code, raw) -> {
                String field = "attributes." + code;
                AttributeDef def = defs.get(code);
                if (def == null) {
                    errors.add(ErrorDetail.of(field, axes.containsKey(code) ? "IS_VARIANT_OPTION" : "UNKNOWN_ATTRIBUTE",
                            axes.containsKey(code) ? code + " is set on each variant, not on the product"
                                    : code + " is not an attribute of this category"));
                    return;
                }
                if (raw == null || raw instanceof Map || raw instanceof List) {
                    errors.add(ErrorDetail.of(field, "INVALID_VALUE", "Must be a single text value"));
                    return;
                }
                canonical(def, raw.toString(), field, errors).ifPresent(v -> clean.put(code, v));
            });
        }
        for (AttributeDef def : ctx.descriptive()) {
            if (def.required() && !clean.containsKey(def.code()) && (input == null || !input.containsKey(def.code()))) {
                errors.add(ErrorDetail.of("attributes." + def.code(), "ATTRIBUTE_REQUIRED", def.label() + " is required"));
            }
        }
        return clean;
    }

    /** Variant options must have exactly the category's variant axes (e.g. color and size). */
    public static Map<String, String> options(CategoryContext ctx, Map<String, String> input, String field, List<ErrorDetail> errors) {
        Map<String, AttributeDef> axes = byCode(ctx.axes());
        Map<String, String> clean = new TreeMap<>();
        Map<String, String> given = input == null ? Map.of() : input;
        given.forEach((code, raw) -> {
            AttributeDef def = axes.get(code);
            if (def == null) {
                errors.add(ErrorDetail.of(field + "." + code, "UNKNOWN_OPTION", code + " is not a variant option of this category"));
                return;
            }
            canonical(def, raw, field + "." + code, errors).ifPresent(v -> clean.put(code, v));
        });
        for (AttributeDef def : axes.values()) {
            if (!given.containsKey(def.code())) {
                errors.add(ErrorDetail.of(field + "." + def.code(), "OPTION_REQUIRED", def.label() + " is required"));
            }
        }
        return clean;
    }

    /** Image option filter: any subset of the variant axes, e.g. {"color":"Red"}. */
    public static Map<String, String> optionFilter(CategoryContext ctx, Map<String, String> input, List<ErrorDetail> errors) {
        if (input == null || input.isEmpty()) {
            return null;
        }
        Map<String, AttributeDef> axes = byCode(ctx.axes());
        Map<String, String> clean = new TreeMap<>();
        input.forEach((code, raw) -> {
            AttributeDef def = axes.get(code);
            if (def == null) {
                errors.add(ErrorDetail.of("optionFilter." + code, "UNKNOWN_OPTION", code + " is not a variant option of this category"));
                return;
            }
            canonical(def, raw, "optionFilter." + code, errors).ifPresent(v -> clean.put(code, v));
        });
        return clean;
    }

    /** Same options regardless of letter case: {"color":"Red"} and {"color":"red"} give the same key. */
    public static String optionKey(Map<String, String> options) {
        return new TreeMap<>(options).entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue().trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.joining("|"));
    }

    public static boolean hasSizeChart(List<Map<String, Object>> sizeChart) {
        return sizeChart != null && !sizeChart.isEmpty();
    }

    public static void sizeChart(CategoryContext ctx, List<Map<String, Object>> chart, List<ErrorDetail> errors) {
        if (chart == null) {
            return;
        }
        boolean hasSizeAxis = ctx.axes().stream().anyMatch(a -> a.code().equals("size"));
        for (int i = 0; i < chart.size(); i++) {
            Map<String, Object> row = chart.get(i);
            if (row == null || row.isEmpty()) {
                errors.add(ErrorDetail.of("sizeChart[" + i + "]", "INVALID_VALUE", "Size chart rows can't be empty"));
            } else if (hasSizeAxis && (row.get("size") == null || row.get("size").toString().isBlank())) {
                errors.add(ErrorDetail.of("sizeChart[" + i + "].size", "INVALID_VALUE", "Each size chart row needs a size"));
            }
        }
    }

    /** Trims the value and, when the category has an allowed list, returns the list's spelling (so "red" becomes "Red"). */
    private static Optional<String> canonical(AttributeDef def, String raw, String field, List<ErrorDetail> errors) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            errors.add(ErrorDetail.of(field, "INVALID_VALUE", def.label() + " can't be empty"));
            return Optional.empty();
        }
        if (value.length() > MAX_VALUE_LENGTH) {
            errors.add(ErrorDetail.of(field, "INVALID_VALUE", def.label() + " is too long"));
            return Optional.empty();
        }
        if (def.allowedValues() == null || def.allowedValues().isEmpty()) {
            return Optional.of(value);
        }
        Optional<String> match = def.allowedValues().stream().filter(v -> v.equalsIgnoreCase(value)).findFirst();
        if (match.isEmpty()) {
            errors.add(ErrorDetail.of(field, "VALUE_NOT_ALLOWED", def.label() + " must be one of " + def.allowedValues()));
        }
        return match;
    }

    private static Map<String, AttributeDef> byCode(List<AttributeDef> defs) {
        return defs.stream().collect(Collectors.toMap(AttributeDef::code, Function.identity(), (a, b) -> b, LinkedHashMap::new));
    }
}
