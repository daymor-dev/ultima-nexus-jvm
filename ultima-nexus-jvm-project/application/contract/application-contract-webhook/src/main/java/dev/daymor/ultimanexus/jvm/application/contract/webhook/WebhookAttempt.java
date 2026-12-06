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
 * How far a delivery has got and what the last attempt returned.
 *
 * <p>
 * These four values are the part of a delivery that changes on every
 * attempt, so they travel together: an outcome is never recorded without
 * also moving the count and the schedule, and separating them would let a
 * caller store a status that disagrees with the attempt that produced it.
 * </p>
 *
 * {@snippet :
 *
 * WebhookAttempt attempt = WebhookAttempt.first();
 *
 * WebhookAttempt afterFailure = attempt.failed(503, "unavailable", Instant.now().plusSeconds(30));
 * }
 *
 * @param  status        where the delivery stands.
 * @param  count         how many attempts have been made.
 * @param  nextAttemptAt when the next attempt is due, or {@code null} when
 *                       none is.
 * @param  statusCode    the last HTTP status received, or {@code null} when
 *                       no response was.
 * @param  error         the last failure detail, or {@code null}.
 * @author               Malcolm Rozé
 * @see                  WebhookDelivery
 * @since                0.9.0
 */
public record WebhookAttempt(
    WebhookDeliveryStatus status, int count, @Nullable Instant nextAttemptAt, @Nullable Integer statusCode,
    @Nullable String error) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param status        the delivery status.
     * @param count         the attempt count.
     * @param nextAttemptAt when the next attempt is due, or {@code null}.
     * @param statusCode    the last HTTP status, or {@code null}.
     * @param error         the last failure detail, or {@code null}.
     */
    public WebhookAttempt {

        Objects.requireNonNull(status, "status");

        if (count < 0) {

            throw new IllegalArgumentException("count must not be negative");
        }
    }

    /**
     * Returns the state a delivery starts in, due immediately.
     *
     * @return the pending attempt state.
     */
    public static WebhookAttempt first() {

        return new WebhookAttempt(WebhookDeliveryStatus.PENDING, 0, Instant.now(), null, null);
    }

    /**
     * Returns this state advanced by an accepted attempt.
     *
     * @param  acceptedStatus the accepting HTTP status.
     * @return                the delivered state.
     */
    public WebhookAttempt delivered(final int acceptedStatus) {

        return new WebhookAttempt(WebhookDeliveryStatus.DELIVERED, count + 1, null, acceptedStatus, null);
    }

    /**
     * Returns this state advanced by a failed attempt.
     *
     * @param  failedStatus the HTTP status received, or {@code null} when
     *                      the endpoint could not be reached.
     * @param  detail       the failure detail.
     * @param  retryAt      when the next attempt becomes due.
     * @return              the failed state.
     */
    public WebhookAttempt failed(final @Nullable Integer failedStatus, final String detail, final Instant retryAt) {

        return new WebhookAttempt(WebhookDeliveryStatus.FAILED, count + 1, retryAt, failedStatus, detail);
    }

    /**
     * Returns this state advanced by a final, abandoned attempt.
     *
     * @param  failedStatus the last HTTP status received, or {@code null}.
     * @param  detail       the failure detail.
     * @return              the dead-lettered state.
     */
    public WebhookAttempt deadLettered(final @Nullable Integer failedStatus, final String detail) {

        return new WebhookAttempt(WebhookDeliveryStatus.DEAD_LETTERED, count + 1, null, failedStatus, detail);
    }

    /**
     * Returns the state a replayed delivery restarts from.
     *
     * <p>
     * The count restarts rather than continuing, because the reason to
     * replay is that the endpoint has been fixed — carrying the exhausted
     * count forward would abandon the delivery again immediately.
     * </p>
     *
     * @return the requeued attempt state.
     */
    public WebhookAttempt requeued() {

        return new WebhookAttempt(WebhookDeliveryStatus.PENDING, 0, Instant.now(), statusCode, error);
    }
}
