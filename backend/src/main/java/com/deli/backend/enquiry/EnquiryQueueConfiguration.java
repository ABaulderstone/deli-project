package com.deli.backend.enquiry;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.azure.core.http.jdk.httpclient.JdkHttpClientBuilder;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.storage.common.policy.RequestRetryOptions;
import com.azure.storage.common.policy.RetryPolicyType;
import com.azure.storage.queue.QueueClient;
import com.azure.storage.queue.QueueClientBuilder;

/** Clients for the enquiry queue and its poison queue. Like Blob Storage: Azurite by connection string, otherwise the managed identity. */
@Configuration
@EnableConfigurationProperties({ EnquiryQueueProperties.class, EnquiryReplyProperties.class })
public class EnquiryQueueConfiguration {

    private static final Logger log = LoggerFactory.getLogger(EnquiryQueueConfiguration.class);

    @Bean
    EnquiryQueues enquiryQueues(EnquiryQueueProperties properties) {
        if (!properties.isConfigured()) {
            log.warn("Enquiries are off: set STORAGE_QUEUE_ENDPOINT (app.enquiries.queue-endpoint) to read the "
                    + "storefront's enquiry queue");
            return EnquiryQueues.OFF;
        }
        return new EnquiryQueues(client(properties, properties.queueName()),
                client(properties, properties.poisonQueueName()));
    }

    private static QueueClient client(EnquiryQueueProperties properties, String queueName) {
        QueueClientBuilder builder = new QueueClientBuilder()
                .httpClient(new JdkHttpClientBuilder().build())
                .retryOptions(retryOptions())
                .queueName(queueName);
        if (properties.usesConnectionString()) {
            builder.connectionString(properties.connectionString());
        } else {
            String endpoint = properties.queueEndpoint().strip();
            builder.endpoint(endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint)
                    .credential(new DefaultAzureCredentialBuilder().build());
        }
        return builder.buildClient();
    }

    /**
     * 2 tries, 5 s each, 0.5 s apart. The SDK's default (4 tries with exponential backoff) spends
     * about 45 s on a queue it can't reach, and a drain runs inside a staff request (the Enquiries
     * list, the dashboard), so a queue outage would hang those pages that long. With these, a
     * refused connection fails in about 0.5 s and an unresponsive one in about 10 s; whatever a
     * failed drain leaves, the next one picks up (messages never expire). Blob Storage keeps the
     * defaults: image uploads are worth retrying.
     */
    static RequestRetryOptions retryOptions() {
        return new RequestRetryOptions(RetryPolicyType.FIXED, 2, Duration.ofSeconds(5), Duration.ofMillis(500),
                Duration.ofMillis(500), null);
    }

    /** The two queues, as one bean so nothing mixes them up. Both {@code null} when enquiries are off. */
    public record EnquiryQueues(QueueClient inbox, QueueClient poison) {

        static final EnquiryQueues OFF = new EnquiryQueues(null, null);

        public boolean enabled() {
            return inbox != null;
        }
    }
}
