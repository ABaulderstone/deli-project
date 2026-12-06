-- Units a variant's size can be measured in (mirrors product/entities/UnitOfMeasure; add new
-- values with a migration), and a size and its unit must be given together or not at all.
-- Safe to add as-is: no endpoint has created variants before this migration.
ALTER TABLE product_variants ADD
    CONSTRAINT ck_product_variants_unit_size_uom
        CHECK (unit_size_uom IN ('G', 'KG', 'ML', 'L', 'EACH', 'SLICE', 'PACK')),
    CONSTRAINT ck_product_variants_unit_size_pair
        CHECK ((unit_size IS NULL AND unit_size_uom IS NULL)
            OR (unit_size IS NOT NULL AND unit_size_uom IS NOT NULL));
