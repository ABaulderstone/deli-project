package com.deli.backend.enquiry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import com.azure.storage.common.policy.RequestRetryOptions;

/** The queue clients must give up quickly: a drain runs inside a staff request. */
class EnquiryQueueConfigurationTest {

    /** Azurite's well-known account, at a port nothing listens on. */
    private static final String UNREACHABLE = "DefaultEndpointsProtocol=http;AccountName=devstoreaccount1;"
            + "AccountKey=Eby8vdM02xNOcqFlqUwJPLlmEtlCDXJ1OUzFT50uSRZ6IFsuFq2UVErCz4I6tq/K1SZFPTOtr/KBHBeksoGMGw==;"
            + "QueueEndpoint=http://127.0.0.1:1/devstoreaccount1;";

    @Test
    void retryOptions_areShort() {
        RequestRetryOptions options = EnquiryQueueConfiguration.retryOptions();

        assertThat(options.getMaxTries()).isEqualTo(2);
        assertThat(options.getTryTimeoutDuration()).isEqualTo(Duration.ofSeconds(5));
    }

    @Test
    void unreachableQueue_failsWithinSeconds() {
        var properties = new EnquiryQueueProperties(null, UNREACHABLE, "enquiries", "enquiries-poison", 320,
                Duration.ZERO, 5);
        var queues = new EnquiryQueueConfiguration().enquiryQueues(properties);

        // the SDK's default retries took about 45 s here
        assertTimeoutPreemptively(Duration.ofSeconds(3),
                () -> assertThatThrownBy(() -> queues.inbox().createIfNotExists()).isInstanceOf(RuntimeException.class));
    }
}
