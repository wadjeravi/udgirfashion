package com.texity.udgirfashion.catalog.service;

import java.text.Normalizer;
import java.util.Locale;

final class Slugs {

    private static final int MAX_LENGTH = 200;

    private Slugs() {
    }

    /** "Red Cotton Kurta!" → "red-cotton-kurta". Titles with no Latin letters (e.g. Marathi) become "product". */
    static String slugify(String title) {
        String plain = Normalizer.normalize(title, Normalizer.Form.NFKD).replaceAll("\\p{M}", "");
        String slug = plain.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        if (slug.length() > MAX_LENGTH) {
            slug = slug.substring(0, MAX_LENGTH).replaceAll("-+$", "");
        }
        return slug.isEmpty() ? "product" : slug;
    }
}
