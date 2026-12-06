import { faPlus } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useLocation } from "react-router";
import ProductList from "../../features/products/components/ProductList/ProductList";
import { useProducts } from "../../features/products/hooks/product-hooks";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import ButtonLink from "../../ui/components/ButtonLink/ButtonLink";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";

/** Location state the product page passes after deleting a product, so this page can say so. */
export interface ProductDeletedState {
  deleted: string;
}

export default function ProductsPage() {
  const products = useProducts();
  const location = useLocation();
  const deletedName = (location.state as ProductDeletedState | null)?.deleted;

  return (
    <>
      <PageHeader
        title="Products"
        description="Everything on the shelves, with their sizes and prices."
        actions={
          <ButtonLink to="/products/new">
            <FontAwesomeIcon icon={faPlus} className="mr-2" />
            Add product
          </ButtonLink>
        }
      />
      {deletedName && (
        <div className="mb-6">
          <Alert variant="info" title="Product deleted">
            {deletedName} has been deleted.
          </Alert>
        </div>
      )}

      {products.isPending ? (
        <Spinner label="Loading products" />
      ) : products.isError ? (
        <div className="flex flex-col items-start gap-3">
          <Alert variant="error" title="Couldn't load products">
            {products.error.message}
          </Alert>
          <Button
            variant="secondary"
            onClick={() => products.refetch()}
            disabled={products.isFetching}
          >
            Try again
          </Button>
        </div>
      ) : products.data.length === 0 ? (
        <Alert variant="info">
          No products yet. Add the first one to start filling the shelves.
        </Alert>
      ) : (
        <ProductList products={products.data} />
      )}
    </>
  );
}
