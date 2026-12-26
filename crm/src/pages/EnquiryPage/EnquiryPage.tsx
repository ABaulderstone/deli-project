import { useParams } from "react-router";
import EnquiryDetails from "../../features/enquiries/components/EnquiryDetails/EnquiryDetails";
import SendEnquiryReply from "../../features/enquiries/components/SendEnquiryReply/SendEnquiryReply";
import {
  useEnquiry,
  useUpdateEnquiryStatus,
} from "../../features/enquiries/hooks/enquiry-hooks";
import { ApiError } from "../../lib/api/api-error";
import Alert from "../../ui/components/Alert/Alert";
import Button from "../../ui/components/Button/Button";
import ButtonLink from "../../ui/components/ButtonLink/ButtonLink";
import PageHeader from "../../ui/components/PageHeader/PageHeader";
import Spinner from "../../ui/components/Spinner/Spinner";

const backLink = (
  <ButtonLink to="/enquiries" variant="secondary">
    Back to enquiries
  </ButtonLink>
);

export default function EnquiryPage() {
  const { id = "" } = useParams();
  const enquiry = useEnquiry(id);
  const updateStatus = useUpdateEnquiryStatus(id);

  if (enquiry.isPending) {
    return <Spinner label="Loading enquiry" />;
  }

  if (enquiry.isError) {
    const notFound =
      enquiry.error instanceof ApiError && enquiry.error.status === 404;
    return (
      <>
        <PageHeader
          title={notFound ? "Enquiry not found" : "Enquiry"}
          actions={backLink}
        />
        {notFound ? (
          <Alert variant="info">There's no enquiry at this address.</Alert>
        ) : (
          <div className="flex flex-col items-start gap-3">
            <Alert variant="error" title="Couldn't load the enquiry">
              {enquiry.error.message}
            </Alert>
            <Button
              variant="secondary"
              onClick={() => enquiry.refetch()}
              disabled={enquiry.isFetching}
            >
              Try again
            </Button>
          </div>
        )}
      </>
    );
  }

  return (
    <>
      <PageHeader
        title={`Enquiry from ${enquiry.data.name}`}
        description={enquiry.data.type}
        actions={backLink}
      />
      <EnquiryDetails
        enquiry={enquiry.data}
        replyForm={<SendEnquiryReply enquiry={enquiry.data} />}
        onChangeStatus={(status) => updateStatus.mutate(status)}
        saving={updateStatus.isPending}
        error={updateStatus.isError ? updateStatus.error.message : undefined}
      />
    </>
  );
}
