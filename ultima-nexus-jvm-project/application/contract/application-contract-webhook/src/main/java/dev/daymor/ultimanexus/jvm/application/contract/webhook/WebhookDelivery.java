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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One event's delivery to one subscription, and how it has gone so far.
 *
 * <p>
 * A delivery is created when an event matches a subscription and lives until
 * it is accepted or abandoned, accumulating attempts in between. It is the
 * unit an operator inspects and replays, and the unit a retry schedule acts
 * on — {@link WebhookAttempt#nextAttemptAt()} is when the next attempt
 * becomes due, which is how backoff is expressed without holding a thread.
 * </p>
 *
 * <p>
 * What identifies the delivery is separated from what changes on each
 * attempt: the target and the event are fixed for its whole life, while the
 * attempt state advances. Every transition returns a new delivery rather
 * than mutating this one, so a delivery observed mid-pipeline cannot change
 * underneath its reader.
 * </p>
 *
 * {@snippet :
 *
 * WebhookDelivery delivery = WebhookDelivery.pending("dlv_4c8e", "sub_7f3a", event);
 *
 * WebhookDelivery afterFailure = delivery.failed(503, "endpoint unavailable", Instant.now().plusSeconds(60));
 * }
 *
 * @param  id             the delivery's identifier.
 * @param  subscriptionId the subscription being delivered to.
 * @param  event          the event being delivered.
 * @param  attempt        how far the delivery has got.
 * @param  updatedAt      when the delivery last changed.
 * @author                Malcolm Rozé
 * @see                   WebhookDeliveryPort
 * @since                 0.9.0
 */
public record WebhookDelivery(
    String id, String subscriptionId, WebhookEvent event, WebhookAttempt attempt, Instant updatedAt) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param id             the delivery identifier.
     * @param subscriptionId the target subscription.
     * @param event          the event delivered.
     * @param attempt        the attempt state.
     * @param updatedAt      the last change instant.
     */
    public WebhookDelivery {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(subscriptionId, "subscriptionId");
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(attempt, "attempt");
        Objects.requireNonNull(updatedAt, "updatedAt");
    }

    /**
     * Creates a delivery awaiting its first attempt.
     *
     * @param  id             the delivery identifier.
     * @param  subscriptionId the target subscription.
     * @param  event          the event to deliver.
     * @return                the pending delivery.
     */
    public static WebhookDelivery pending(final String id, final String subscriptionId, final WebhookEvent event) {

        return new WebhookDelivery(id, subscriptionId, event, WebhookAttempt.first(), Instant.now());
    }

    /**
     * Returns where the delivery stands.
     *
     * @return the delivery status.
     */
    public WebhookDeliveryStatus status() {

        return attempt.status();
    }

    /**
     * Returns how many attempts have been made.
     *
     * @return the attempt count.
     */
    public int attempts() {

        return attempt.count();
    }

    /**
     * Returns when the next attempt is due.
     *
     * @return the next attempt instant, or {@code null} when none is due.
     */
    public @Nullable Instant nextAttemptAt() {

        return attempt.nextAttemptAt();
    }

    /**
     * Returns the last HTTP status received.
     *
     * @return the status, or {@code null} when the endpoint was unreachable.
     */
    public @Nullable Integer lastStatusCode() {

        return attempt.statusCode();
    }

    /**
     * Returns the last failure detail.
     *
     * @return the detail, or {@code null} when nothing has failed.
     */
    public @Nullable String lastError() {

        return attempt.error();
    }

    /**
     * Returns this delivery accepted by the endpoint.
     *
     * @param  statusCode the accepting HTTP status.
     * @return            the delivered copy.
     */
    public WebhookDelivery delivered(final int statusCode) {

        return advanced(attempt.delivered(statusCode));
    }

    /**
     * Returns this delivery failed, with the next attempt due.
     *
     * @param  statusCode the HTTP status received, or {@code null} when the
     *                    endpoint could not be reached at all.
     * @param  error      the failure detail.
     * @param  retryAt    when the next attempt becomes due.
     * @return            the failed copy.
     */
    public WebhookDelivery failed(final @Nullable Integer statusCode, final String error, final Instant retryAt) {

        return advanced(attempt.failed(statusCode, error, retryAt));
    }

    /**
     * Returns this delivery abandoned after exhausting its retry budget.
     *
     * @param  statusCode the last HTTP status received, or {@code null}.
     * @param  error      the failure detail.
     * @return            the dead-lettered copy.
     */
    public WebhookDelivery deadLettered(final @Nullable Integer statusCode, final String error) {

        return advanced(attempt.deadLettered(statusCode, error));
    }

    /**
     * Returns this delivery made due again with a fresh attempt budget.
     *
     * @return the requeued copy.
     */
    public WebhookDelivery requeued() {

        return advanced(attempt.requeued());
    }

    private WebhookDelivery advanced(final WebhookAttempt next) {

        return new WebhookDelivery(id, subscriptionId, event, next, Instant.now());
    }
}
