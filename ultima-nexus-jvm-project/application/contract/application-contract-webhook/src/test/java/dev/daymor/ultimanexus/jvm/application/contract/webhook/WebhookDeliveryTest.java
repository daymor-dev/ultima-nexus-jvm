/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebhookDelivery}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookDeliveryTest {

    /** The subscription the test deliveries target. */
    private static final String SUBSCRIPTION_ID = "sub_7f3a";

    /** The failure detail recorded when an endpoint cannot be reached. */
    private static final String REFUSED = "connection refused";

    /** The status an accepting endpoint returns. */
    private static final int ACCEPTED_STATUS = 200;

    /** The status a temporarily unavailable endpoint returns. */
    private static final int UNAVAILABLE_STATUS = 503;

    /** The status a permanently broken endpoint returns. */
    private static final int ERROR_STATUS = 500;

    /** The delay before the scheduled retry in the failure cases. */
    private static final long RETRY_DELAY_SECONDS = 30L;

    /** The delivery under test. */
    private final WebhookDelivery delivery = WebhookDelivery.pending("dlv_1", SUBSCRIPTION_ID, event());

    @Test
    void shouldStartPendingWithNoAttemptsWhenCreated() {

        assertThat(delivery.status()).isEqualTo(WebhookDeliveryStatus.PENDING);
        assertThat(delivery.attempts()).isZero();
    }

    @Test
    void shouldStopSchedulingWhenAccepted() {

        final WebhookDelivery accepted = delivery.delivered(ACCEPTED_STATUS);

        assertThat(accepted.status()).isEqualTo(WebhookDeliveryStatus.DELIVERED);
        assertThat(accepted.attempts()).isEqualTo(1);
        assertThat(accepted.nextAttemptAt()).as("an accepted delivery must never be attempted again").isNull();
    }

    @Test
    void shouldScheduleTheNextAttemptWhenFailed() {

        final Instant retryAt = Instant.now().plusSeconds(RETRY_DELAY_SECONDS);

        final WebhookDelivery failed = delivery.failed(UNAVAILABLE_STATUS, "unavailable", retryAt);

        assertThat(failed.status()).isEqualTo(WebhookDeliveryStatus.FAILED);
        assertThat(failed.attempts()).isEqualTo(1);
        assertThat(failed.nextAttemptAt()).isEqualTo(retryAt);
        assertThat(failed.lastStatusCode()).isEqualTo(UNAVAILABLE_STATUS);
    }

    @Test
    void shouldRecordNoStatusWhenTheEndpointWasUnreachable() {

        final WebhookDelivery failed = delivery.failed(null, REFUSED, Instant.now());

        // Absent rather than a synthetic code, so it cannot be confused with a status the endpoint really returned.
        assertThat(failed.lastStatusCode()).isNull();
        assertThat(failed.lastError()).isEqualTo(REFUSED);
    }

    @Test
    void shouldStopSchedulingWhenDeadLettered() {

        final WebhookDelivery abandoned = delivery.deadLettered(ERROR_STATUS, "still failing");

        assertThat(abandoned.status()).isEqualTo(WebhookDeliveryStatus.DEAD_LETTERED);
        assertThat(abandoned.nextAttemptAt()).as("an abandoned delivery must not be retried on its own").isNull();
    }

    private static WebhookEvent event() {

        return WebhookEvent.of("evt_1", "Order.CREATED", EntityRef.of("Order", "42"), EventPayload.of("{}", "acme"));
    }
}
