import { zodResolver } from "@hookform/resolvers/zod";
import { useEffect, useState } from "react";
import { useForm } from "react-hook-form";
import { Link, useNavigate } from "react-router";
import UnsavedChangesPrompt from "../../app/UnsavedChangesPrompt/UnsavedChangesPrompt";
import { useCategories } from "../../features/categories/hooks/category-hooks";
import { toCreateProductRequest } from "../../features/products/api/product-mappers";
import ProductForm from "../../features/products/components/ProductForm/ProductForm";
import {
  productFormDefaults,
  productFormSchema,
  type ProductFormValues,
} from "../../features/products/components/ProductForm/schema";
import { useCreateProduct } from "../../features/products/hooks/product-hooks";
import { applyProductErrors } from "../../features/products/utils/product-errors";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";
import { textLinkClasses } from "../../ui/styles/link";

/** Location state the product page reads to say "Product created". */
export interface ProductCreatedState {
  created: true;
}

export default function NewProductPage() {
  const navigate = useNavigate();
  const categories = useCategories();
  const createProduct = useCreateProduct();
  const methods = useForm<ProductFormValues>({
    resolver: zodResolver(productFormSchema),
    defaultValues: productFormDefaults,
  });
  const [createdId, setCreatedId] = useState<string | null>(null);
  const { isDirty } = methods.formState;

  // navigate after the re-render that turns the unsaved-changes guard off (see the prompt)
  useEffect(() => {
    if (createdId) {
      const state: ProductCreatedState = { created: true };
      navigate(`/products/${createdId}`, { state });
    }
  }, [createdId, navigate]);

  const onSubmit = (values: ProductFormValues) =>
    createProduct.mutate(toCreateProductRequest(values), {
      onSuccess: (product) => setCreatedId(product.id),
      onError: (error) => applyProductErrors(methods.setError, error),
    });

  return (
    <>
      <PageHeader
        title="Add product"
        description="Its details, then each size or option it comes in. Images can be added after saving."
      />
      <UnsavedChangesPrompt when={isDirty && createdId === null} />

      {categories.isPending ? (
        <Spinner label="Loading categories" />
      ) : categories.isError ? (
        <div className="flex flex-col items-start gap-3">
          <Alert variant="error" title="Couldn't load categories">
            {categories.error.message}
          </Alert>
          <Button
            variant="secondary"
            onClick={() => categories.refetch()}
            disabled={categories.isFetching}
          >
            Try again
          </Button>
        </div>
      ) : categories.data.length === 0 ? (
        <Alert variant="info" title="Add a category first">
          Every product belongs to a category.{" "}
          <Link to="/categories" className={textLinkClasses}>
            Go to categories
          </Link>
        </Alert>
      ) : (
        <div className="max-w-3xl">
          <ProductForm
            methods={methods}
            categories={categories.data}
            onSubmit={onSubmit}
            onCancel={() => navigate("/products")}
            submitting={createProduct.isPending || createdId !== null}
          />
        </div>
      )}
    </>
  );
}
