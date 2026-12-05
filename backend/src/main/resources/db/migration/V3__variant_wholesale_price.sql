-- Wholesale price per product variant (not shown to customers on the storefront).
-- NOT NULL with no default: fine while product_variants is empty (no product endpoints exist yet).
ALTER TABLE product_variants ADD wholesale_price DECIMAL(10,2) NOT NULL;
