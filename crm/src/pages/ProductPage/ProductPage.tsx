import { faPlus, faTrash } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useEffect, useState } from "react";
import { useLocation, useNavigate, useParams } from "react-router";
import { useCategories } from "../../features/categories/hooks/category-hooks";
import AddVariantDialog from "../../features/products/components/AddVariantDialog/AddVariantDialog";
import DeleteImageDialog from "../../features/products/components/DeleteImageDialog/DeleteImageDialog";
import DeleteProductDialog from "../../features/products/components/DeleteProductDialog/DeleteProductDialog";
import DeleteVariantDialog from "../../features/products/components/DeleteVariantDialog/DeleteVariantDialog";
import EditImageAltTextDialog from "../../features/products/components/EditImageAltTextDialog/EditImageAltTextDialog";
import EditProductDetails from "../../features/products/components/EditProductDetails/EditProductDetails";
import EditVariantDialog from "../../features/products/components/EditVariantDialog/EditVariantDialog";
import ProductImageCard from "../../features/products/components/ProductImageCard/ProductImageCard";
import UploadImageDialog from "../../features/products/components/UploadImageDialog/UploadImageDialog";
import VariantTable from "../../features/products/components/VariantTable/VariantTable";
import { MAX_VARIANTS } from "../../features/products/components/ProductForm/schema";
import {
  useProduct,
  useReorderVariants,
} from "../../features/products/hooks/product-hooks";
import type { Product, Variant } from "../../features/products/types";
import { ApiError } from "../../lib/api/api-error";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import ButtonLink from "../../ui/components/ButtonLink/ButtonLink";
import Modal from "../../ui/components/Modal/Modal";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";
import type { ProductCreatedState } from "../NewProductPage/NewProductPage";
import type { ProductDeletedState } from "../ProductsPage/ProductsPage";

type ModalState =
  | null
  | { type: "add-variant" }
  | { type: "edit-variant"; variant: Variant }
  | { type: "delete-variant"; variant: Variant }
  | { type: "delete-product" }
  | { type: "upload-image" }
  | { type: "edit-image-alt" }
  | { type: "delete-image" };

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

  return <ProductEditor product={product.data} justCreated={justCreated} />;
}

interface ProductEditorProps {
  product: Product;
  justCreated: boolean;
}

/**
 * The edit page once the product has loaded: its details (one form, saved together), its image
 * (uploaded, described or removed through dialogs) and its variants (each change saved on its
 * own, through a dialog or the move buttons).
 */
function ProductEditor({ product, justCreated }: ProductEditorProps) {
  const navigate = useNavigate();
  const categories = useCategories();
  const reorder = useReorderVariants(product.id);
  const [modal, setModal] = useState<ModalState>(null);
  const [deleted, setDeleted] = useState(false);
  const close = () => setModal(null);

  // navigate after the re-render that turns the unsaved-changes guard off (see the prompt)
  useEffect(() => {
    if (deleted) {
      const state: ProductDeletedState = { deleted: product.name };
      navigate("/products", { state });
    }
  }, [deleted, navigate, product.name]);

  const deleteButton = (
    <Button
      variant="danger"
      onClick={() => setModal({ type: "delete-product" })}
    >
      <FontAwesomeIcon icon={faTrash} className="mr-2" />
      Delete product
    </Button>
  );

  return (
    <>
      <PageHeader
        title={product.name}
        actions={
          <div className="flex flex-wrap gap-2">
            {backLink}
            {deleteButton}
          </div>
        }
      />
      {justCreated && (
        <div className="mb-6">
          <Alert variant="info" title="Product created">
            You can keep editing it here, and add an image below.
          </Alert>
        </div>
      )}

      <div className="flex max-w-4xl flex-col gap-8">
        <section aria-labelledby="details-heading">
          <h2 id="details-heading" className="mb-3 text-lg font-semibold">
            Details
          </h2>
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
          ) : (
            <div className="border-line bg-surface rounded-xl border p-4">
              <EditProductDetails
                product={product}
                categories={categories.data}
                guard={!deleted}
              />
            </div>
          )}
        </section>

        <section aria-labelledby="image-heading">
          <h2 id="image-heading" className="mb-3 text-lg font-semibold">
            Image
          </h2>
          <ProductImageCard
            product={product}
            onUpload={() => setModal({ type: "upload-image" })}
            onEditAltText={() => setModal({ type: "edit-image-alt" })}
            onRemove={() => setModal({ type: "delete-image" })}
          />
        </section>

        <section aria-labelledby="variants-heading">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
            <h2 id="variants-heading" className="text-lg font-semibold">
              Sizes and prices
            </h2>
            <Button
              variant="secondary"
              onClick={() => setModal({ type: "add-variant" })}
              disabled={product.variants.length >= MAX_VARIANTS}
            >
              <FontAwesomeIcon icon={faPlus} className="mr-2" />
              Add variant
            </Button>
          </div>
          {reorder.isError && (
            <div className="mb-3">
              <Alert variant="error" title="Couldn't save the new order">
                {reorder.error.message} The list has been reloaded.
              </Alert>
            </div>
          )}
          <VariantTable
            variants={product.variants}
            onEdit={(variant) => setModal({ type: "edit-variant", variant })}
            onDelete={(variant) =>
              setModal({ type: "delete-variant", variant })
            }
            onReorder={(ids) => reorder.mutate(ids)}
            reordering={reorder.isPending}
          />
        </section>
      </div>

      <Modal
        title="Add variant"
        open={modal?.type === "add-variant"}
        onClose={close}
      >
        <AddVariantDialog product={product} onDone={close} />
      </Modal>
      <Modal
        title={
          modal?.type === "edit-variant"
            ? `Edit ${modal.variant.label}`
            : "Edit variant"
        }
        open={modal?.type === "edit-variant"}
        onClose={close}
      >
        {modal?.type === "edit-variant" && (
          <EditVariantDialog
            product={product}
            variant={modal.variant}
            onDone={close}
          />
        )}
      </Modal>
      <Modal
        title={
          modal?.type === "delete-variant"
            ? `Delete ${modal.variant.label}?`
            : "Delete variant"
        }
        open={modal?.type === "delete-variant"}
        onClose={close}
      >
        {modal?.type === "delete-variant" && (
          <DeleteVariantDialog
            product={product}
            variant={modal.variant}
            onDone={close}
          />
        )}
      </Modal>
      <Modal
        title={product.image ? "Replace image" : "Upload image"}
        open={modal?.type === "upload-image"}
        onClose={close}
      >
        <UploadImageDialog product={product} onDone={close} />
      </Modal>
      <Modal
        title="Edit alt text"
        open={modal?.type === "edit-image-alt"}
        onClose={close}
      >
        <EditImageAltTextDialog product={product} onDone={close} />
      </Modal>
      <Modal
        title="Remove image?"
        open={modal?.type === "delete-image"}
        onClose={close}
      >
        <DeleteImageDialog product={product} onDone={close} />
      </Modal>
      <Modal
        title={`Delete ${product.name}?`}
        open={modal?.type === "delete-product"}
        onClose={close}
      >
        <DeleteProductDialog
          product={product}
          onCancel={close}
          onDeleted={() => setDeleted(true)}
        />
      </Modal>
    </>
  );
}
