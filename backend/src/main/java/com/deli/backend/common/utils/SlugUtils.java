package com.deli.backend.common.utils;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

/**
 * Turns a name into a URL slug: lower-case ASCII letters, digits and single hyphens.
 *
 * <p>Accented letters are transliterated, not dropped: the text is decomposed (NFD, so "è"
 * becomes "e" plus a combining grave accent) and the combining marks are removed. A few letters
 * have no decomposition and are mapped by hand ({@link #SPECIAL_LETTERS}). Anything else outside
 * a–z, 0–9, ASCII whitespace and hyphens is dropped (e.g. "&", CJK text, a non-breaking space).
 *
 * <p>The CRM's {@code crm/src/lib/slugify.ts} mirrors this to preview slugs. Both are tested
 * against {@code shared/slug-cases.json}: add cases there, and change both together.
 */
public final class SlugUtils {

    /** Lower-case letters NFD doesn't decompose into a base letter plus marks. */
    private static final Map<String, String> SPECIAL_LETTERS = Map.of(
            "ß", "ss", "æ", "ae", "œ", "oe", "ø", "o", "ł", "l", "đ", "d", "ð", "d", "þ", "th");

    private SlugUtils() {
    }

    public static String slugify(String input) {
        // Locale.ROOT: under a Turkish default locale "I".toLowerCase() would be a dotless "ı"
        String text = input.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, String> letter : SPECIAL_LETTERS.entrySet()) {
            text = text.replace(letter.getKey(), letter.getValue());
        }
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("[\\s-]+", "-")
                .replaceAll("^-|-$", "");
    }
}
