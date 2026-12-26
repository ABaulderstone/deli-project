import { faPlus } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import AttentionCard from "../../features/dashboard/components/AttentionCard/AttentionCard";
import RecentlyChanged from "../../features/dashboard/components/RecentlyChanged/RecentlyChanged";
import StatTile from "../../features/dashboard/components/StatTile/StatTile";
import { useDashboardSummary } from "../../features/dashboard/hooks/dashboard-hooks";
import type { DashboardSummary } from "../../features/dashboard/types";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import ButtonLink from "../../ui/components/ButtonLink/ButtonLink";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";

const inactiveDetail = (count: number) =>
  count === 0 ? "None inactive" : `${count} inactive`;

export default function DashboardPage() {
  const summary = useDashboardSummary();

  return (
    <>
      <PageHeader
        title="Dashboard"
        description="New enquiries, and how the catalogue looks right now."
      />
      {summary.isPending ? (
        <Spinner label="Loading the dashboard" />
      ) : summary.isError ? (
        <div className="flex flex-col items-start gap-3">
          <Alert variant="error" title="Couldn't load the dashboard">
            {summary.error.message}
          </Alert>
          <Button
            variant="secondary"
            onClick={() => summary.refetch()}
            disabled={summary.isFetching}
          >
            Try again
          </Button>
        </div>
      ) : (
        <Summary summary={summary.data} />
      )}
    </>
  );
}

function Summary({ summary }: { summary: DashboardSummary }) {
  const { products, categories } = summary;
  const noProducts = products.active + products.inactive === 0;

  return (
    <div className="flex flex-col gap-8">
      <section aria-labelledby="enquiries-heading">
        <h2 id="enquiries-heading" className="mb-3 text-lg font-semibold">
          Enquiries
        </h2>
        <div className="grid gap-4 sm:grid-cols-2">
          <StatTile
            label="New enquiries"
            value={summary.newEnquiries}
            detail={
              summary.newEnquiries === 0
                ? "All caught up"
                : "From the website's contact form"
            }
            to="/enquiries"
            linkLabel="View enquiries"
          />
        </div>
      </section>

      <section aria-labelledby="catalogue-heading">
        <h2 id="catalogue-heading" className="mb-3 text-lg font-semibold">
          Catalogue
        </h2>
        <div className="grid gap-4 sm:grid-cols-2">
          <StatTile
            label="Active products"
            value={products.active}
            detail={inactiveDetail(products.inactive)}
            to="/products"
            linkLabel="View products"
          />
          <StatTile
            label="Active categories"
            value={categories.active}
            detail={inactiveDetail(categories.inactive)}
            to="/categories"
            linkLabel="View categories"
          />
        </div>
      </section>

      {noProducts ? (
        <div className="flex flex-col items-start gap-3">
          <Alert variant="info">
            No products yet. Add the first one to start filling the shelves.
          </Alert>
          <ButtonLink to="/products/new">
            <FontAwesomeIcon icon={faPlus} className="mr-2" />
            Add product
          </ButtonLink>
        </div>
      ) : (
        <>
          <section aria-labelledby="attention-heading">
            <h2 id="attention-heading" className="text-lg font-semibold">
              Needs attention
            </h2>
            <p className="mt-1 mb-3 text-sm">
              Active products only: inactive ones aren't on the website.
            </p>
            <div className="grid gap-4 lg:grid-cols-3">
              <AttentionCard
                title="No image"
                allClearText="Every active product has an image."
                attention={summary.withoutImage}
              />
              <AttentionCard
                title="No description"
                allClearText="Every active product has a description."
                attention={summary.withoutDescription}
              />
              <AttentionCard
                title="Missing prices"
                hint="A size without a retail price. Prices aren't on the website, so this is for staff."
                allClearText="Every active size has a retail price."
                attention={summary.withoutPrices}
              />
            </div>
          </section>

          <section aria-labelledby="recent-heading">
            <h2 id="recent-heading" className="mb-3 text-lg font-semibold">
              Recently changed
            </h2>
            <RecentlyChanged
              products={summary.recentlyChanged}
              labelledBy="recent-heading"
            />
          </section>
        </>
      )}
    </div>
  );
}
