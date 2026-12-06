package com.deli.backend.storefront.dtos;

import java.util.List;

/** An active category with at least one visible product. See {@link PublicCatalog}. */
public record PublicCategory(String name, String slug, int sortOrder, List<PublicProduct> products) {
}
