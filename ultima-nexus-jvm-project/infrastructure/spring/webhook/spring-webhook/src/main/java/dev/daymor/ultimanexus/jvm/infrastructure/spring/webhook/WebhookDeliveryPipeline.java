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
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookClaim;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscriptionPort;

/**
 * Turns each event into the deliveries it is owed, then drains them.
 *
 * <p>
 * The two halves are deliberately separate. Fanning out only records what is
 * owed, so publishing an event stays fast and cannot be slowed — or failed —
 * by a subscriber that is down. Draining then attempts what was recorded,
 * applying backoff and giving up only when the retry budget is spent.
 * </p>
 *
 * <p>
 * Delivery is at-least-once: a crash between sending and recording the
 * outcome leaves the delivery due, so it is sent again. That is why every
 * delivery carries the event's stable identifier — a consumer deduplicates on
 * it rather than assuming each arrival is a distinct occurrence.
 * </p>
 *
 * {@snippet :
 *
 * pipeline.fanOut(event);
 *
 * int attempted = pipeline.drain(100);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookRetryPolicy
 * @since  0.9.0
 */
public class WebhookDeliveryPipeline {

    /** The registry the matching subscriptions are read from. */
    private final WebhookSubscriptionPort subscriptions;

    /** The record every delivery and attempt is written to. */
    private final WebhookDeliveryPort deliveries;

    /** Performs one signed attempt. */
    private final WebhookDispatchPort dispatcher;

    /** Decides what each attempt's result makes of its delivery. */
    private final WebhookAttemptOutcomes outcomes;

    /** The clock the schedule is computed against. */
    private final Clock clock;

    /** How long a claimed delivery stays held before another drainer may take it over. */
    private final Duration claimLease;

    /**
     * Creates a pipeline over the registry, the delivery record and the
     * dispatcher.
     *
     * @param subscriptions the subscription registry.
     * @param deliveries    the delivery record.
     * @param dispatcher    performs one attempt.
     * @param retryPolicy   the retry schedule.
     * @param clock         the clock the schedule is computed against.
     * @param claimLease    how long a claimed delivery stays held; longer
     *                      than one attempt can take, so a live attempt is
     *                      never taken over.
     */
    public WebhookDeliveryPipeline(
        final WebhookSubscriptionPort subscriptions, final WebhookDeliveryPort deliveries,
        final WebhookDispatchPort dispatcher, final WebhookRetryPolicy retryPolicy, final Clock clock,
        final Duration claimLease) {

        this.subscriptions = Objects.requireNonNull(subscriptions, "subscriptions");
        this.deliveries = Objects.requireNonNull(deliveries, "deliveries");
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.outcomes = new WebhookAttemptOutcomes(retryPolicy, clock);
        this.clock = Objects.requireNonNull(clock, "clock");
        this.claimLease = Objects.requireNonNull(claimLease, "claimLease");
    }

    /**
     * Records the event as owed to every subscription that wants it.
     *
     * <p>
     * Only the tenant's own subscriptions are considered, so an event raised
     * in one tenant can never reach another tenant's endpoint.
     * </p>
     *
     * @param  event the event being published.
     * @return       how many deliveries were recorded.
     */
    public int fanOut(final WebhookEvent event) {

        final List<WebhookSubscription> matching = subscriptions.findMatching(event.type(), event.tenant());

        for (final WebhookSubscription subscription: matching) {

            deliveries.enqueue(subscription, event);
        }
        final int recorded = matching.size();
        WebhookDeliveryLog.enqueued(event.type(), event.id(), recorded);
        return recorded;
    }

    /**
     * Claims the deliveries that are due and attempts each one.
     *
     * <p>
     * Each delivery is claimed just before it is attempted, so another
     * instance draining at the same time never sends it too. Claiming one at
     * a time is what lets the lease cover a single attempt: attempts here run
     * one after another, and a lease stamped on the whole batch up front
     * could lapse before its last delivery was reached. An outcome is
     * recorded only while the claim is still held: when an attempt outlived
     * its lease and another drainer took the delivery over, that drainer's
     * outcome stands.
     * </p>
     *
     * @param  batchSize the greatest number of deliveries to attempt.
     * @return           how many were attempted.
     */
    public int drain(final int batchSize) {

        int attempted = 0;

        while (attempted < batchSize) {

            final Instant now = clock.instant();
            final List<WebhookClaim> claims = deliveries.claimDue(now, now.plus(claimLease), 1);

            if (claims.isEmpty()) {

                WebhookDeliveryLog.claimed(attempted);
                return attempted;
            }
            final WebhookClaim claim = claims.getFirst();
            final WebhookDelivery outcome = attempt(claim.delivery());

            if (deliveries.finish(claim, outcome)) {

                WebhookDeliveryLog.finished(outcome);
            } else {

                WebhookDeliveryLog.lapsed(outcome);
            }
            attempted++;
        }
        WebhookDeliveryLog.claimed(attempted);
        return attempted;
    }

    private WebhookDelivery attempt(final WebhookDelivery delivery) {

        final Optional<WebhookSubscription> subscription
            = subscriptions.find(delivery.subscriptionId(), delivery.event().tenant());
        final Optional<String> secret = subscriptions.secretOf(delivery.subscriptionId());

        if (subscription.isEmpty() || secret.isEmpty()) {

            return outcomes.revoked(delivery);
        }
        return outcomes.of(delivery, dispatcher.dispatch(subscription.get(), delivery.event(), secret.get()));
    }
}
