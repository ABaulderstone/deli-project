import { faPlus } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useState } from "react";
import CategoryList from "../../features/categories/components/CategoryList/CategoryList";
import CreateCategoryDialog from "../../features/categories/components/CreateCategoryDialog/CreateCategoryDialog";
import DeleteCategoryDialog from "../../features/categories/components/DeleteCategoryDialog/DeleteCategoryDialog";
import EditCategoryDialog from "../../features/categories/components/EditCategoryDialog/EditCategoryDialog";
import { useCategories } from "../../features/categories/hooks/category-hooks";
import type { Category } from "../../features/categories/types";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import Modal from "../../ui/components/Modal/Modal";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";

type ModalState =
  | null
  | { type: "create" }
  | { type: "edit"; category: Category }
  | { type: "delete"; category: Category };

export default function CategoriesPage() {
  const categories = useCategories();
  const [modal, setModal] = useState<ModalState>(null);
  const close = () => setModal(null);

  const addButton = (
    <Button onClick={() => setModal({ type: "create" })}>
      <FontAwesomeIcon icon={faPlus} className="mr-2" />
      Add category
    </Button>
  );

  return (
    <>
      <PageHeader
        title="Categories"
        description="Group products for the storefront menu."
        actions={addButton}
      />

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
        <Alert variant="info">
          No categories yet. Add the first one to start organising products.
        </Alert>
      ) : (
        <CategoryList
          categories={categories.data}
          onEdit={(category) => setModal({ type: "edit", category })}
          onDelete={(category) => setModal({ type: "delete", category })}
        />
      )}

      <Modal
        title="Add category"
        open={modal?.type === "create"}
        onClose={close}
      >
        <CreateCategoryDialog onDone={close} />
      </Modal>
      <Modal
        title={
          modal?.type === "edit"
            ? `Edit ${modal.category.name}`
            : "Edit category"
        }
        open={modal?.type === "edit"}
        onClose={close}
      >
        {modal?.type === "edit" && (
          <EditCategoryDialog category={modal.category} onDone={close} />
        )}
      </Modal>
      <Modal
        title={
          modal?.type === "delete"
            ? `Delete ${modal.category.name}?`
            : "Delete category"
        }
        open={modal?.type === "delete"}
        onClose={close}
      >
        {modal?.type === "delete" && (
          <DeleteCategoryDialog category={modal.category} onDone={close} />
        )}
      </Modal>
    </>
  );
}
