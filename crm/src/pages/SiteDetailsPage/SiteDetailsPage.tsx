import BannerStatus from "../../features/shop/components/BannerStatus/BannerStatus";
import EditBanner from "../../features/shop/components/EditBanner/EditBanner";
import EditOpeningHours from "../../features/shop/components/EditOpeningHours/EditOpeningHours";
import {
  useBanner,
  useOpeningHours,
} from "../../features/shop/hooks/shop-hooks";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";
import WebsiteStatus from "../../features/site-build/components/WebsiteStatus/WebsiteStatus";
import {
  usePublishNow,
  useSiteBuildStatus,
} from "../../features/site-build/hooks/site-build-hooks";

/**
 * The website: when it last went live (and "Publish changes now"), then what it says about the
 * shop: the banner and the opening hours. Each section loads and saves on its own; anyone who can
 * edit the catalogue (every staff role) can change them.
 */
export default function SiteDetailsPage() {
  const build = useSiteBuildStatus();
  const publish = usePublishNow();
  const banner = useBanner();
  const hours = useOpeningHours();

  return (
    <>
      <PageHeader
        title="Site details"
        description="What the website shows, and when it was last updated."
      />
      <section aria-labelledby="website-heading" className="mb-8 max-w-3xl">
        <h2 id="website-heading" className="mb-3 text-lg font-semibold">
          Website
        </h2>
        {build.isPending ? (
          <Spinner label="Checking the website" />
        ) : build.isError ? (
          <div className="flex flex-col items-start gap-3">
            <Alert variant="error" title="Couldn't check the website">
              {build.error.message}
            </Alert>
            <Button
              variant="secondary"
              onClick={() => build.refetch()}
              disabled={build.isFetching}
            >
              Try again
            </Button>
          </div>
        ) : (
          <div className="border-line bg-surface rounded-xl border p-4">
            <WebsiteStatus
              status={build.data}
              publishing={publish.isPending}
              published={publish.isSuccess}
              // an ApiError's message is the API's detail
              publishError={publish.error?.message}
              onPublish={() => publish.mutate()}
            />
          </div>
        )}
      </section>
      <section aria-labelledby="banner-heading" className="mb-8 max-w-3xl">
        <h2 id="banner-heading" className="mb-1 text-lg font-semibold">
          Website banner
        </h2>
        <p className="mb-3 text-sm">
          A short message across the top of every page, like "Extended Christmas
          hours" or a special.
        </p>
        {banner.isPending ? (
          <Spinner label="Loading the banner" />
        ) : banner.isError ? (
          <div className="flex flex-col items-start gap-3">
            <Alert variant="error" title="Couldn't load the banner">
              {banner.error.message}
            </Alert>
            <Button
              variant="secondary"
              onClick={() => banner.refetch()}
              disabled={banner.isFetching}
            >
              Try again
            </Button>
          </div>
        ) : (
          <div className="flex flex-col gap-3">
            <BannerStatus banner={banner.data} />
            <div className="border-line bg-surface rounded-xl border p-4">
              <EditBanner banner={banner.data} />
            </div>
          </div>
        )}
      </section>
      <section aria-labelledby="hours-heading" className="max-w-3xl">
        <h2 id="hours-heading" className="mb-1 text-lg font-semibold">
          Opening hours
        </h2>
        <p className="mb-3 text-sm">
          Shown in the website's footer and on its Home, About and Contact
          pages. Google Maps and search show the hours from your Google Business
          Profile, so change them there too.
        </p>
        {hours.isPending ? (
          <Spinner label="Loading the opening hours" />
        ) : hours.isError ? (
          <div className="flex flex-col items-start gap-3">
            <Alert variant="error" title="Couldn't load the opening hours">
              {hours.error.message}
            </Alert>
            <Button
              variant="secondary"
              onClick={() => hours.refetch()}
              disabled={hours.isFetching}
            >
              Try again
            </Button>
          </div>
        ) : (
          <div className="border-line bg-surface rounded-xl border p-4">
            <EditOpeningHours hours={hours.data} />
          </div>
        )}
      </section>
    </>
  );
}
