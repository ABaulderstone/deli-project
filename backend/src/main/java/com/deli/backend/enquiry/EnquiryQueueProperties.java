package com.deli.backend.enquiry;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * The queue the storefront's function puts enquiries on ({@code app.enquiries.*}), validated at
 * startup.
 *
 * <ul>
 * <li>{@code queueEndpoint}: the queue service URL ({@code https://<account>.queue.core.windows.net})
 * for prod, which signs in with {@code DefaultAzureCredential} (the container app's identity, with
 * "Storage Queue Data Message Processor" on the queue and "Message Sender" on the poison queue).</li>
 * <li>{@code connectionString}: Azurite in dev and test instead ({@code UseDevelopmentStorage=true},
 * which means {@code 127.0.0.1:10001}). With neither, enquiries are off: nothing is drained, and
 * startup logs a warning (so an API deployed before the infra that sets the endpoint still runs).</li>
 * <li>{@code queueName} / {@code poisonQueueName}: a message that can't be read, or keeps failing,
 * is moved to the poison queue for a person to look at.</li>
 * <li>{@code maxPerDrain}: messages handled per drain at most, so one request never runs long.</li>
 * <li>{@code minInterval}: a drain within this long of the last one is skipped (the dashboard and
 * the list ask together).</li>
 * <li>{@code maxDequeueCount}: tries before a message that fails to save goes to the poison queue.</li>
 * </ul>
 */
@Validated
@ConfigurationProperties("app.enquiries")
public record EnquiryQueueProperties(
        String queueEndpoint,
        String connectionString,
        @NotNull @Pattern(regexp = QUEUE_NAME, message = QUEUE_MESSAGE) String queueName,
        @NotNull @Pattern(regexp = QUEUE_NAME, message = QUEUE_MESSAGE) String poisonQueueName,
        @DefaultValue("320") @Min(1) @Max(5000) int maxPerDrain,
        @DefaultValue("5s") @NotNull Duration minInterval,
        @DefaultValue("5") @Min(1) int maxDequeueCount) {

    static final String QUEUE_NAME = "^[a-z0-9](?!.*--)[a-z0-9-]{1,61}[a-z0-9]$";
    static final String QUEUE_MESSAGE = "must be a valid queue name (3-63 lowercase letters, digits, single hyphens)";

    public boolean usesConnectionString() {
        return StringUtils.hasText(connectionString);
    }

    /** False when there's no way to reach the queue: enquiries are off. */
    public boolean isConfigured() {
        return usesConnectionString() || StringUtils.hasText(queueEndpoint);
    }
}
