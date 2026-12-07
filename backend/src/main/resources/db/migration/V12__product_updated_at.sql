-- When a product, one of its variants or its image last changed (the dashboard's "recently
-- changed"). Set by the application on every write; existing rows start at their creation time.
ALTER TABLE products ADD updated_at DATETIMEOFFSET(6) NOT NULL
    CONSTRAINT df_products_updated_at DEFAULT SYSDATETIMEOFFSET();
GO

UPDATE products SET updated_at = created_at;
GO

CREATE INDEX idx_products_updated_at ON products(updated_at DESC);
