-- The storefront's banner ("Extended Christmas hours", "20% off ..."), edited in the CRM. At most one
-- row (id is always 1); no row means no banner.
--   enabled:      staff's on/off switch
--   text:         plain text, required while enabled
--   link_type:    where the banner links (PRODUCT, CATEGORY, HOURS), or NULL for no link; a product
--                 or category link keeps its id, and loses it (SET NULL) if that row is deleted
--   starts_at / ends_at: optional window; the public catalog leaves an ended banner out, and the
--                 storefront's script hides it outside the window between builds
CREATE TABLE site_banner (
    id TINYINT NOT NULL,
    enabled BIT NOT NULL,
    text NVARCHAR(120) NULL,
    link_type NVARCHAR(10) NULL,
    link_product_id UNIQUEIDENTIFIER NULL
        CONSTRAINT fk_site_banner_product REFERENCES products(id) ON DELETE SET NULL,
    link_category_id UNIQUEIDENTIFIER NULL
        CONSTRAINT fk_site_banner_category REFERENCES categories(id) ON DELETE SET NULL,
    starts_at DATETIMEOFFSET(6) NULL,
    ends_at DATETIMEOFFSET(6) NULL,
    CONSTRAINT pk_site_banner PRIMARY KEY (id),
    CONSTRAINT ck_site_banner_single_row CHECK (id = 1),
    CONSTRAINT ck_site_banner_link_type CHECK (link_type IN ('PRODUCT', 'CATEGORY', 'HOURS')),
    CONSTRAINT ck_site_banner_text CHECK (enabled = 0 OR text IS NOT NULL),
    CONSTRAINT ck_site_banner_window CHECK (starts_at IS NULL OR ends_at IS NULL OR ends_at > starts_at)
);
