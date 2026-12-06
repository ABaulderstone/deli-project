-- The client doesn't want prices on the public website, so a variant no longer needs one. The
-- columns stay (nullable) so pricing can come back without another schema change: staff can still
-- record a price and a wholesale price in the CRM. Neither is published to /public/** for now.
ALTER TABLE product_variants ALTER COLUMN price DECIMAL(10,2) NULL;
ALTER TABLE product_variants ALTER COLUMN wholesale_price DECIMAL(10,2) NULL;
