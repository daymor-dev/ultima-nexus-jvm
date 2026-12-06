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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryStatus;

/**
 * Reports what the webhook delivery pipeline did, on one logger for both
 * stacks.
 *
 * <p>
 * Delivery happens away from the request that raised the event, so without
 * these lines an operator cannot tell a change nobody subscribed to from a
 * delivery that was recorded but never attempted, or attempted and refused.
 * Each line carries identifiers, types, counts and HTTP statuses only —
 * never a signing secret or a delivered body.
 * </p>
 *
 * <p>
 * Routine polling that finds nothing is logged at {@code DEBUG}; recording,
 * attempting and failing are logged at {@code INFO}; giving up on a
 * delivery, or an outcome that could not be recorded, at {@code WARN}.
 * </p>
 *
 * {@snippet :
 *
 * WebhookDeliveryLog.enqueued("Order.CREATED", "evt_1", 2);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDeliveryPipeline
 * @since  0.9.0
 */
public final class WebhookDeliveryLog {

    /** The one logger every webhook pipeline reports on. */
    private static final Logger LOGGER = LoggerFactory.getLogger(WebhookDeliveryLog.class);

    /** A count of nothing. */
    private static final long NONE = 0L;

    private WebhookDeliveryLog() {

        // Not instantiable
    }

    /**
     * Reports that an event was offered to its subscribers.
     *
     * {@snippet :
     *
     * WebhookDeliveryLog.enqueued(event.type(), event.id(), matching.size());
     * }
     *
     * @param eventType     the event type.
     * @param eventId       the event identifier.
     * @param subscriptions how many deliveries were recorded for it.
     */
    public static void enqueued(final String eventType, final String eventId, final long subscriptions) {

        if (subscriptions == NONE) {

            LOGGER.debug("Webhook event {} ({}) has no matching subscription", eventType, eventId);
            return;
        }
        LOGGER.info("Webhook event {} ({}) recorded for {} subscription(s)", eventType, eventId, subscriptions);
    }

    /**
     * Reports how many due deliveries one drain pass claimed.
     *
     * {@snippet :
     *
     * WebhookDeliveryLog.claimed(claims.size());
     * }
     *
     * @param count how many deliveries were claimed.
     */
    public static void claimed(final long count) {

        if (count == NONE) {

            LOGGER.debug("No webhook delivery is due");
            return;
        }
        LOGGER.info("Claimed {} due webhook delivery(ies)", count);
    }

    /**
     * Reports how one attempt ended, once its outcome was recorded.
     *
     * {@snippet :
     *
     * WebhookDeliveryLog.finished(outcome);
     * }
     *
     * @param outcome the delivery in its post-attempt state.
     */
    public static void finished(final WebhookDelivery outcome) {

        report(outcome.id(), outcome.status(), outcome.attempts(), outcome.lastStatusCode());
    }

    /**
     * Reports an attempt whose outcome was not recorded, because its claim
     * lapsed and another instance took the delivery over.
     *
     * {@snippet :
     *
     * WebhookDeliveryLog.lapsed(outcome);
     * }
     *
     * @param outcome the delivery in the state this attempt would have left.
     */
    public static void lapsed(final WebhookDelivery outcome) {

        final String deliveryId = outcome.id();
        final WebhookDeliveryStatus status = outcome.status();
        LOGGER.warn("Webhook delivery {} ended {} but was not recorded: its claim lapsed and another instance took "
            + "it over", deliveryId, status);
    }

    private static void report(
        final String deliveryId, final WebhookDeliveryStatus status, final int attempts,
        final @Nullable Integer statusCode) {

        if (status == WebhookDeliveryStatus.DEAD_LETTERED) {

            LOGGER.warn("Webhook delivery {} dead-lettered after {} attempt(s), last HTTP status {}", deliveryId,
                attempts, statusCode);
            return;
        }
        LOGGER.info("Webhook delivery {} is {} after {} attempt(s), last HTTP status {}", deliveryId, status, attempts,
            statusCode);
    }
}
