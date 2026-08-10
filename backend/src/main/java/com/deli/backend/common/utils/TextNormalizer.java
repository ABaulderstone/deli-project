package com.deli.backend.common.utils;

public final class TextNormalizer {

    public static String clean(String value) {
        return value == null ? null : value.trim().replaceAll("\\s+", " ");
    }
}
