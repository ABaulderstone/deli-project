-- Images move to Azure Blob Storage, so the column name stops naming a provider. No rows exist yet
-- (uploads aren't built), so this is a plain rename.
EXEC sp_rename 'dbo.product_images.s3_key', 'storage_key', 'COLUMN';
