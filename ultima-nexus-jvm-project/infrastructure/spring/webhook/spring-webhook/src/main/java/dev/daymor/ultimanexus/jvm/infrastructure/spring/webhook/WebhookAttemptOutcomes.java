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

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;

/**
 * Decides what one attempt's result makes of a delivery.
 *
 * <p>
 * Shared by the blocking and the non-blocking pipeline, so the retry and
 * dead-letter decisions are identical on both stacks: an accepted delivery
 * is done, a refused one waits the policy's backoff before its next attempt,
 * and one whose budget is spent is dead-lettered.
 * </p>
 *
 * {@snippet :
 *
 * WebhookAttemptOutcomes outcomes = new WebhookAttemptOutcomes(WebhookRetryPolicy.defaultPolicy(), Clock.systemUTC());
 *
 * WebhookDelivery outcome = outcomes.of(delivery, dispatcher.dispatch(subscription, delivery.event(), secret));
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookRetryPolicy
 * @since  0.9.0
 */
public final class WebhookAttemptOutcomes {

    /** Recorded when an accepted result carries no status of its own. */
    private static final int UNKNOWN_STATUS = 0;

    /** Decides how long to wait and when to give up. */
    private final WebhookRetryPolicy retryPolicy;

    /** The clock the next attempt is scheduled against. */
    private final Clock clock;

    /**
     * Creates the outcome rules over a retry schedule.
     *
     * @param retryPolicy the retry schedule.
     * @param clock       the clock the next attempt is scheduled against.
     */
    public WebhookAttemptOutcomes(final WebhookRetryPolicy retryPolicy, final Clock clock) {

        this.retryPolicy = Objects.requireNonNull(retryPolicy, "retryPolicy");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Returns the delivery as the attempt's result leaves it.
     *
     * {@snippet :
     *
     * WebhookDelivery outcome = outcomes.of(delivery, WebhookDispatchResult.accepted(204));
     * }
     *
     * @param  delivery the delivery that was attempted.
     * @param  result   what the endpoint answered.
     * @return          the delivered, failed or dead-lettered delivery.
     */
    public WebhookDelivery of(final WebhookDelivery delivery, final WebhookDispatchResult result) {

        if (result.accepted()) {

            return delivery.delivered(statusOf(result));
        }
        final int attempts = delivery.attempts() + 1;
        final String detail = detailOf(result);

        if (retryPolicy.exhausted(attempts)) {

            return delivery.deadLettered(result.statusCode(), detail);
        }
        final Instant retryAt = clock.instant().plus(retryPolicy.backoffFor(attempts));
        return delivery.failed(result.statusCode(), detail, retryAt);
    }

    /**
     * Returns the delivery abandoned because its subscription was revoked
     * while it was owed.
     *
     * <p>
     * Abandoning it is correct — there is nobody left to receive it — and
     * dead-lettering rather than deleting keeps the record of what was
     * dropped.
     * </p>
     *
     * {@snippet :
     *
     * WebhookDelivery outcome = outcomes.revoked(delivery);
     * }
     *
     * @param  delivery the delivery whose subscription no longer exists.
     * @return          the dead-lettered delivery.
     */
    public WebhookDelivery revoked(final WebhookDelivery delivery) {

        return delivery.deadLettered(null, "subscription " + delivery.subscriptionId() + " no longer exists");
    }

    private static String detailOf(final WebhookDispatchResult result) {

        final String reported = result.detail();

        if (reported == null) {

            return "delivery failed";
        }
        return reported;
    }

    private static int statusOf(final WebhookDispatchResult result) {

        final Integer statusCode = result.statusCode();

        if (statusCode == null) {

            return UNKNOWN_STATUS;
        }
        return statusCode;
    }
}
