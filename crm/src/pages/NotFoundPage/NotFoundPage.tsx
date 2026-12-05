import { Link } from "react-router";
import PageHeader from "../../ui/components/PageHeader/PageHeader";

export default function NotFoundPage() {
  return (
    <>
      <PageHeader
        title="Page not found"
        description="There's nothing at this address."
      />
      <Link
        to="/"
        className="text-accent focus-visible:ring-accent/40 rounded text-sm font-medium underline-offset-4 hover:underline focus-visible:ring-2 focus-visible:outline-none"
      >
        Back to the dashboard
      </Link>
    </>
  );
}
