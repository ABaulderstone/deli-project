import Alert from "../../ui/components/Alert/Alert";
import PageHeader from "../../ui/components/PageHeader/PageHeader";

export default function CategoriesPage() {
  return (
    <>
      <PageHeader
        title="Categories"
        description="Group products for the storefront menu."
      />
      <Alert variant="info">
        Coming soon: list, add, edit and remove categories.
      </Alert>
    </>
  );
}
