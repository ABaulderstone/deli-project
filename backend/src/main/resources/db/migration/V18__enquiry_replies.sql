-- Replies staff send to an enquiry from the CRM (POST /enquiries/{id}/replies). The API emails the
-- customer from enquiries@<domain> and records the reply here; the customer's answer goes to the
-- shop's inbox, not back into the CRM.
--   request_id: the CRM's idempotency key, so a retried or double-clicked send emails once
--   sent_by:    the staff member (users are never deleted); their name is read when shown
-- Deleting an enquiry deletes its replies.
CREATE TABLE enquiry_replies (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_enquiry_replies PRIMARY KEY DEFAULT NEWID(),
    enquiry_id UNIQUEIDENTIFIER NOT NULL
        CONSTRAINT fk_enquiry_replies_enquiry REFERENCES enquiries(id) ON DELETE CASCADE,
    request_id UNIQUEIDENTIFIER NOT NULL,
    body NVARCHAR(4000) NOT NULL,
    sent_by UNIQUEIDENTIFIER NOT NULL CONSTRAINT fk_enquiry_replies_user REFERENCES users(id),
    sent_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT uq_enquiry_replies_request UNIQUE (enquiry_id, request_id)
);

CREATE INDEX ix_enquiry_replies_enquiry ON enquiry_replies (enquiry_id, sent_at);
