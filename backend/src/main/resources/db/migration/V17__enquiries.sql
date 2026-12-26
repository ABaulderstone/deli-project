-- Enquiries from the storefront's contact form. The storefront's function puts each one on the
-- `enquiries` Storage queue; the API moves them here when staff open the CRM (EnquiryInbox).
--   message_id:  the id the function gave the queue message. Delivery is at-least-once, so it's
--                unique: a message read twice makes one row
--   received_at: when the function accepted it (not when it was moved here: that's created_at)
--   type:        one of the storefront form's types, stored as sent (the list is the storefront's)
--   status:      NEW until staff mark it REPLIED or CLOSED; status_changed_at is when it last changed
--                (for a retention rule later)
CREATE TABLE enquiries (
    id UNIQUEIDENTIFIER NOT NULL CONSTRAINT pk_enquiries PRIMARY KEY DEFAULT NEWID(),
    message_id UNIQUEIDENTIFIER NOT NULL CONSTRAINT uq_enquiries_message_id UNIQUE,
    received_at DATETIMEOFFSET(6) NOT NULL,
    name NVARCHAR(100) NOT NULL,
    email NVARCHAR(254) NOT NULL,
    phone NVARCHAR(30) NULL,
    type NVARCHAR(50) NOT NULL,
    message NVARCHAR(2000) NOT NULL,
    page NVARCHAR(200) NULL,
    status NVARCHAR(10) NOT NULL CONSTRAINT df_enquiries_status DEFAULT 'NEW',
    status_changed_at DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL CONSTRAINT df_enquiries_created_at DEFAULT SYSDATETIMEOFFSET(),
    CONSTRAINT ck_enquiries_status CHECK (status IN ('NEW', 'REPLIED', 'CLOSED'))
);

-- the CRM's list: newest first, often filtered by status
CREATE INDEX ix_enquiries_status_received ON enquiries (status, received_at DESC);
CREATE INDEX ix_enquiries_received ON enquiries (received_at DESC);
