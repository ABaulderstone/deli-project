import Alert from "../../ui/components/Alert/Alert";
import PageHeader from "../../ui/components/PageHeader/PageHeader";

export default function DashboardPage() {
  return (
    <>
      <PageHeader title="Dashboard" />
      <Alert variant="info">An overview of the catalogue will live here.</Alert>
    </>
  );
}
