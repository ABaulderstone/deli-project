import { faPlus } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import ProductList from "../../features/products/components/ProductList/ProductList";
import { useProducts } from "../../features/products/hooks/product-hooks";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import ButtonLink from "../../ui/components/ButtonLink/ButtonLink";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";

export default function ProductsPage() {
  const products = useProducts();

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
