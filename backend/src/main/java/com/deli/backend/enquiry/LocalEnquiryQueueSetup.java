package com.deli.backend.enquiry;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.deli.backend.enquiry.EnquiryQueueConfiguration.EnquiryQueues;

/**
 * Creates both queues in Azurite on startup in dev and test (the storefront's dev server creates
 * the inbox too). In prod they're infrastructure ({@code infra/modules/storage.bicep}). Unlike image
 * storage, a missing Azurite only logs: the API runs without enquiries.
 */
@Component
@Profile({ "dev", "test" })
@Order(0)
public class LocalEnquiryQueueSetup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LocalEnquiryQueueSetup.class);

    private final EnquiryQueues queues;

    public LocalEnquiryQueueSetup(EnquiryQueues queues) {
        this.queues = queues;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!queues.enabled()) {
            return;
        }
        try {
            queues.inbox().createIfNotExists();
            queues.poison().createIfNotExists();
        } catch (RuntimeException e) {
            log.warn("Couldn't create the enquiry queues in Azurite ({}). Is its queue service on :10001? In "
                    + "Docker, rebuild the backend after a Dockerfile change: docker compose up -d --build backend",
                    NestedExceptionUtils.getMostSpecificCause(e));
            log.debug("Enquiry queue setup failure", e);
        }
    }
}
