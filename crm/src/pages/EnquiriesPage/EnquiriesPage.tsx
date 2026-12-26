import { useCallback, useEffect, useMemo } from "react";
import { useSearchParams } from "react-router";
import EnquiryList from "../../features/enquiries/components/EnquiryList/EnquiryList";
import { useEnquiries } from "../../features/enquiries/hooks/enquiry-hooks";
import {
  type EnquiryFilter,
  type EnquiryListParams,
  parseEnquiryParams,
  toEnquirySearchParams,
} from "../../features/enquiries/utils/list-params";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Pagination from "../../ui/components/Pagination/Pagination";
import SegmentedControl from "../../ui/components/SegmentedControl/SegmentedControl";
import Spinner from "../../ui/components/Spinner/Spinner";

const FILTER_OPTIONS: { value: EnquiryFilter; label: string }[] = [
  { value: "new", label: "New" },
  { value: "replied", label: "Replied" },
  { value: "closed", label: "Closed" },
  { value: "all", label: "All" },
];

const EMPTY: Record<EnquiryFilter, string> = {
  new: "No new enquiries. New ones from the website's contact form appear here.",
  replied: "No enquiries marked as replied.",
  closed: "No closed enquiries.",
  all: "No enquiries yet. They arrive from the website's contact form.",
};

const resultSummary = (page: number, size: number, total: number) => {
  const first = (page - 1) * size + 1;
  const last = Math.min(page * size, total);
  const noun = total === 1 ? "enquiry" : "enquiries";
  return first === 1 && last === total
    ? `${total} ${noun}`
    : `Showing ${first}–${last} of ${total} ${noun}`;
};

/**
 * Enquiries from the website's contact form, newest first. Opens on the new ones; the status filter
 * and page live in the URL, like the product list. Each visit asks the API again, which also moves
 * in any enquiries still waiting on the queue.
 */
export default function EnquiriesPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const params = useMemo(
    () => parseEnquiryParams(searchParams),
    [searchParams],
  );
  const enquiries = useEnquiries(params);

  const update = useCallback(
    (changes: Partial<EnquiryListParams>, options?: { replace?: boolean }) =>
      setSearchParams(
        (current) =>
          toEnquirySearchParams({
            ...parseEnquiryParams(current),
            page: 1,
            ...changes,
          }),
        options,
      ),
    [setSearchParams],
  );
  const hrefFor = (page: number) => {
    const query = toEnquirySearchParams({ ...params, page }).toString();
    return query ? `/enquiries?${query}` : "/enquiries";
  };

  // a page past the end (e.g. after closing the last one on it): go to the last page with some
  const pastTheEnd =
    !enquiries.isPlaceholderData &&
    enquiries.data !== undefined &&
    enquiries.data.content.length === 0 &&
    enquiries.data.previousPage !== null
      ? enquiries.data.previousPage
      : null;
  useEffect(() => {
    if (pastTheEnd !== null) {
      update({ ...params, page: pastTheEnd }, { replace: true });
    }
  }, [pastTheEnd, params, update]);

  return (
    <>
      <PageHeader
        title="Enquiries"
        description="Messages from the website's contact form. Reply by email, then mark them as replied."
      />
      <div className="mb-6">
        <SegmentedControl
          label="Show"
          options={FILTER_OPTIONS}
          value={params.status}
          onChange={(status) => update({ status })}
        />
      </div>

      {enquiries.isPending ? (
        <Spinner label="Loading enquiries" />
      ) : enquiries.isError ? (
        <div className="flex flex-col items-start gap-3">
          <Alert variant="error" title="Couldn't load enquiries">
            {enquiries.error.message}
          </Alert>
          <Button
            variant="secondary"
            onClick={() => enquiries.refetch()}
            disabled={enquiries.isFetching}
          >
            Try again
          </Button>
        </div>
      ) : (
        <div
          className={`flex flex-col gap-4 transition-opacity ${enquiries.isPlaceholderData ? "opacity-60" : ""}`}
          aria-busy={enquiries.isPlaceholderData}
        >
          <p role="status" className="text-sm">
            {enquiries.data.totalElements === 0
              ? ""
              : resultSummary(
                  params.page,
                  enquiries.data.size,
                  enquiries.data.totalElements,
                )}
          </p>
          {enquiries.data.totalElements === 0 ? (
            <Alert variant="info">{EMPTY[params.status]}</Alert>
          ) : enquiries.data.content.length > 0 ? (
            <EnquiryList enquiries={enquiries.data.content} />
          ) : null}
          <Pagination
            page={enquiries.data.page}
            totalPages={enquiries.data.totalPages}
            previousPage={enquiries.data.previousPage}
            nextPage={enquiries.data.nextPage}
            hrefFor={hrefFor}
            label="Enquiry pages"
          />
        </div>
      )}
    </>
  );
}
