import { Link } from "react-router";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import { textLinkClasses } from "../../ui/styles/link";

export default function NotFoundPage() {
  return (
    <>
      <PageHeader
        title="Page not found"
        description="There's nothing at this address."
      />
      <Link to="/" className={textLinkClasses}>
        Back to the dashboard
      </Link>
    </>
  );
}
