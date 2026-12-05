import Alert from "../../ui/components/Alert/Alert";
import PageHeader from "../../ui/components/PageHeader/PageHeader";

export default function ProductsPage() {
  return (
    <>
      <PageHeader
        title="Products"
        description="Everything on the shelves, with their sizes and prices."
      />
      <Alert variant="info">Coming soon: browse and create products.</Alert>
    </>
  );
}
