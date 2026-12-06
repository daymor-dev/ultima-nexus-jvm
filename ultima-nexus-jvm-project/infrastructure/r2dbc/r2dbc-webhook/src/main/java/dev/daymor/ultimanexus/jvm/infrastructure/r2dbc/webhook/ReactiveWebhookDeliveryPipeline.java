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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Flow;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookClaim;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookAttemptOutcomes;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookDeliveryLog;

/**
 * Fans events out to subscribers and drains them without blocking.
 *
 * <p>
 * Fan-out is where a non-blocking pipeline earns its keep: one event may be
 * owed to many endpoints, and the whole batch can be in flight at once
 * without holding a thread per subscriber.
 * </p>
 *
 * <p>
 * The retry and dead-letter decisions are identical to the blocking peer's,
 * because both read the same {@link WebhookRetryPolicy} — the schedule is a
 * property of the feature, not of the stack it runs on.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Long> attempted = pipeline.drain(100);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookRetryPolicy
 * @since  0.9.0
 */
public class ReactiveWebhookDeliveryPipeline {

    /** The registry the matching subscriptions are read from. */
    private final ReactiveWebhookSubscriptionPort subscriptions;

    /** The record every delivery and attempt is written to. */
    private final ReactiveWebhookDeliveryPort deliveries;

    /** Performs one signed attempt. */
    private final ReactiveWebhookDispatchPort dispatcher;

    /** Decides what each attempt's result makes of its delivery. */
    private final WebhookAttemptOutcomes outcomes;

    /** The clock the schedule is computed against. */
    private final Clock clock;

    /** How long a claimed delivery stays held before another drainer may take it over. */
    private final Duration claimLease;

    /**
     * Creates a pipeline over the reactive registry, record and dispatcher.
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
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The ports, policy and clock are shared singleton collaborators supplied by the container.")
    public ReactiveWebhookDeliveryPipeline(
        final ReactiveWebhookSubscriptionPort subscriptions, final ReactiveWebhookDeliveryPort deliveries,
        final ReactiveWebhookDispatchPort dispatcher, final WebhookRetryPolicy retryPolicy, final Clock clock,
        final Duration claimLease) {

        this.subscriptions = subscriptions;
        this.deliveries = deliveries;
        this.dispatcher = dispatcher;
        this.outcomes = new WebhookAttemptOutcomes(retryPolicy, clock);
        this.clock = clock;
        this.claimLease = claimLease;
    }

    /**
     * Records the event as owed to every subscription that wants it.
     *
     * @param  event the event being published.
     * @return       how many deliveries were recorded.
     */
    public Flow.Publisher<Long> fanOut(final WebhookEvent event) {

        final Mono<Long> recorded
            = Mono.defer(() -> ReactorFlow.toFlux(subscriptions.findMatching(event.type(), event.tenant()))
                .flatMap(subscription -> ReactorFlow.toFlux(deliveries.enqueue(subscription, event)))
                .count()
                .doOnNext(count -> WebhookDeliveryLog.enqueued(event.type(), event.id(), count)));
        return ReactorFlow.toFlow(recorded);
    }

    /**
     * Claims the deliveries that are due and attempts each one.
     *
     * <p>
     * Each delivery is claimed before it is attempted, so another instance
     * draining at the same time never sends it too, and an outcome is
     * recorded only while the claim is still held.
     * </p>
     *
     * <p>
     * The returned publisher is cold: every subscription reads the clock and
     * claims afresh. A scheduler that subscribes to it once per tick — as a
     * reactive {@code @Scheduled} method's publisher is — therefore drains
     * what is due at that tick, not what was due when the publisher was made.
     * </p>
     *
     * @param  batchSize the greatest number of deliveries to attempt.
     * @return           how many were attempted.
     */
    public Flow.Publisher<Long> drain(final int batchSize) {

        final Mono<Long> attempted = Mono.defer(() -> claimDue(batchSize)
            .flatMap(claim -> attempt(claim.delivery()).flatMap(outcome -> finish(claim, outcome)))
            .count()
            .doOnNext(WebhookDeliveryLog::claimed));
        return ReactorFlow.toFlow(attempted);
    }

    private Flux<WebhookClaim> claimDue(final int batchSize) {

        final Instant now = clock.instant();
        return ReactorFlow.toFlux(deliveries.claimDue(now, now.plus(claimLease), batchSize));
    }

    private Mono<Boolean> finish(final WebhookClaim claim, final WebhookDelivery outcome) {

        return ReactorFlow.toMono(deliveries.finish(claim, outcome)).doOnNext(recorded -> {

            if (recorded) {

                WebhookDeliveryLog.finished(outcome);
            } else {

                WebhookDeliveryLog.lapsed(outcome);
            }
        });
    }

    private Mono<WebhookDelivery> attempt(final WebhookDelivery delivery) {

        final Mono<WebhookSubscription> subscription
            = ReactorFlow.toFlux(subscriptions.find(delivery.subscriptionId(), delivery.event().tenant())).next();
        final Mono<String> secret = ReactorFlow.toFlux(subscriptions.secretOf(delivery.subscriptionId())).next();
        return subscription.zipWith(secret)
            .flatMap(pair -> send(delivery, pair.getT1(), pair.getT2()))
            .defaultIfEmpty(outcomes.revoked(delivery));
    }

    private Mono<WebhookDelivery> send(
        final WebhookDelivery delivery, final WebhookSubscription subscription, final String secret) {

        return ReactorFlow.toMono(dispatcher.dispatch(subscription, delivery.event(), secret))
            .map(result -> outcomes.of(delivery, result));
    }
}
