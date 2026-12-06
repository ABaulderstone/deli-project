import { useLocation, useParams } from "react-router";
import ProductDetails from "../../features/products/components/ProductDetails/ProductDetails";
import { useProduct } from "../../features/products/hooks/product-hooks";
import { ApiError } from "../../lib/api/api-error";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import ButtonLink from "../../ui/components/ButtonLink/ButtonLink";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";
import type { ProductCreatedState } from "../NewProductPage/NewProductPage";

const backLink = (
  <ButtonLink to="/products" variant="secondary">
    Back to products
  </ButtonLink>
);

export default function ProductPage() {
  const { id = "" } = useParams();
  const location = useLocation();
  const product = useProduct(id);
  const justCreated =
    (location.state as ProductCreatedState | null)?.created === true;

  if (product.isPending) {
    return <Spinner label="Loading product" />;
  }

  if (product.isError) {
    const notFound =
      product.error instanceof ApiError && product.error.status === 404;
    return (
      <>
        <PageHeader
          title={notFound ? "Product not found" : "Product"}
          actions={backLink}
        />
        {notFound ? (
          <Alert variant="info">
            There's no product at this address. It may have been deleted.
          </Alert>
        ) : (
          <div className="flex flex-col items-start gap-3">
            <Alert variant="error" title="Couldn't load the product">
              {product.error.message}
            </Alert>
            <Button
              variant="secondary"
              onClick={() => product.refetch()}
              disabled={product.isFetching}
            >
              Try again
            </Button>
          </div>
        )}
      </>
    );
  }

  return (
    <>
      <PageHeader title={product.data.name} actions={backLink} />
      {justCreated && (
        <div className="mb-6">
          <Alert variant="info" title="Product created">
            Editing and images are coming soon.
          </Alert>
        </div>
      )}
      <ProductDetails product={product.data} />
    </>
  );
}
