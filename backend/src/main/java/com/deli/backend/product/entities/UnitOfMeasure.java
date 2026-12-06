package com.deli.backend.product.entities;

/**
 * What a variant's {@code unitSize} is measured in. Stored by name; the allowed values are also
 * fixed by {@code ck_product_variants_unit_size_uom} (V5), so add new ones with a migration.
 */
public enum UnitOfMeasure {
    G, KG, ML, L, EACH, SLICE, PACK
}
