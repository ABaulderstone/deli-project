CREATE TABLE categories (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_categories PRIMARY KEY DEFAULT NEWID(),
    name NVARCHAR(255) NOT NULL,
    slug NVARCHAR(255) NOT NULL CONSTRAINT uq_categories_slug UNIQUE,
    sort_order INT NOT NULL DEFAULT 0,
    active BIT NOT NULL DEFAULT 1,
    created_at DATETIMEOFFSET(6) NOT NULL DEFAULT SYSDATETIMEOFFSET()
);

CREATE TABLE products (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_products PRIMARY KEY DEFAULT NEWID(),
    category_id UNIQUEIDENTIFIER NOT NULL CONSTRAINT fk_products_category REFERENCES categories(id),
    name NVARCHAR(255) NOT NULL,
    slug NVARCHAR(255) NOT NULL CONSTRAINT uq_products_slug UNIQUE,
    description NVARCHAR(MAX),
    sort_order INT NOT NULL DEFAULT 0,
    active BIT NOT NULL DEFAULT 1,
    created_at DATETIMEOFFSET(6) NOT NULL DEFAULT SYSDATETIMEOFFSET()
);

CREATE TABLE product_variants (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_product_variants PRIMARY KEY DEFAULT NEWID(),
    product_id UNIQUEIDENTIFIER NOT NULL CONSTRAINT fk_product_variants_product REFERENCES products(id) ON DELETE CASCADE,
    label NVARCHAR(50) NOT NULL,
    unit_size DECIMAL(10,2),
    unit_size_uom NVARCHAR(10),
    price DECIMAL(10,2) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    active BIT NOT NULL DEFAULT 1,
    created_at DATETIMEOFFSET(6) NOT NULL DEFAULT SYSDATETIMEOFFSET(),
    CONSTRAINT uq_product_variant_label UNIQUE (product_id, label)
);

CREATE TABLE product_images (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_product_images PRIMARY KEY DEFAULT NEWID(),
    product_id UNIQUEIDENTIFIER NOT NULL CONSTRAINT fk_product_images_product REFERENCES products(id) ON DELETE CASCADE,
    s3_key NVARCHAR(500) NOT NULL,
    alt_text NVARCHAR(255),
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIMEOFFSET(6) NOT NULL DEFAULT SYSDATETIMEOFFSET()
);

CREATE INDEX idx_products_category_id ON products(category_id);
CREATE INDEX idx_product_images_product_id ON product_images(product_id);
