-- One image per product for now (2026-12-06; whether variants get their own is a question for the
-- client). Replacing an image updates the row in place. To allow a gallery later, swap this back
-- for a plain index.
DROP INDEX idx_product_images_product_id ON product_images;
CREATE UNIQUE INDEX uq_product_images_product_id ON product_images(product_id);
