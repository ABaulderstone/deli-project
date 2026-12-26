package com.deli.backend.common.factory.enquiry;

import java.time.Instant;

import com.deli.backend.enquiry.entities.EnquiryStatus;

/** An enquiry; by default NEW, received now, with generated details and no phone or page. */
public class EnquiryFactoryOptions {

    private final Instant receivedAt;
    private final String name;
    private final String type;
    private final EnquiryStatus status;

    private EnquiryFactoryOptions(Builder builder) {
        this.receivedAt = builder.receivedAt;
        this.name = builder.name;
        this.type = builder.type;
        this.status = builder.status;
    }

    public Instant getReceivedAt() {
        return receivedAt;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public EnquiryStatus getStatus() {
        return status;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Instant receivedAt;
        private String name;
        private String type;
        private EnquiryStatus status;

        public Builder receivedAt(Instant receivedAt) {
            this.receivedAt = receivedAt;
            return this;
        }

        public Builder name(String name) {
            this.name = name;
            return this;
        }

        public Builder type(String type) {
            this.type = type;
            return this;
        }

        public Builder status(EnquiryStatus status) {
            this.status = status;
            return this;
        }

        public EnquiryFactoryOptions build() {
            return new EnquiryFactoryOptions(this);
        }
    }
}
