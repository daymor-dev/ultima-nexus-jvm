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

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.reactivestreams.Publisher;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookClaim;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryStatus;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;

/**
 * Unit tests for {@link ReactiveWebhookDeliveryPipeline}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveWebhookDeliveryPipelineTest {

    /** The subscription the deliveries target. */
    private static final String SUBSCRIPTION_ID = "sub_1";

    /** The tenant every event is raised in. */
    private static final String TENANT = "acme";

    /** The event type the subscription wants. */
    private static final String EVENT_TYPE = "Order.CREATED";

    /** The subscription's signing secret. */
    private static final String SECRET = "whsec_c2VjcmV0";

    /** The endpoint deliveries are POSTed to. */
    private static final URI ENDPOINT = URI.create("https://consumer.example.com/hooks");

    /** The instant the pipeline's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The status a temporarily unavailable endpoint returns. */
    private static final int UNAVAILABLE = 503;

    /** The status an accepting endpoint returns. */
    private static final int ACCEPTED = 202;

    /** The detail a refusing endpoint reports. */
    private static final String UNAVAILABLE_DETAIL = "unavailable";

    /** The batch size the drain requests. */
    private static final int BATCH = 10;

    /** How many times the drain is subscribed to. */
    private static final int SUBSCRIPTIONS = 2;

    /** How long a claim is held. */
    private static final Duration LEASE = Duration.ofMinutes(2);

    /** When a claim taken at {@link #NOW} lapses. */
    private static final Instant LEASE_UNTIL = NOW.plus(LEASE);

    /** The token every claim in these tests is held under. */
    private static final String TOKEN = "claim-1";

    /** The default policy's wait before the second attempt. */
    private static final long FIRST_BACKOFF_SECONDS = 30L;

    /** The delivery under test. */
    private static final String DELIVERY_ID = "dlv_1";

    /** An attempt count one short of the default policy's budget. */
    private static final int ATTEMPTS_BEFORE_LAST = 5;

    /** The registry the pipeline reads subscriptions from. */
    @Mock
    private ReactiveWebhookSubscriptionPort subscriptions;

    /** The record the pipeline writes deliveries to. */
    @Mock
    private ReactiveWebhookDeliveryPort deliveries;

    /** The dispatcher performing one attempt. */
    @Mock
    private ReactiveWebhookDispatchPort dispatcher;

    /** Captures the delivery the pipeline stores after an attempt. */
    @Captor
    private ArgumentCaptor<WebhookDelivery> stored;

    /** The pipeline under test. */
    private ReactiveWebhookDeliveryPipeline pipeline;

    @BeforeEach
    void setUp() {

        pipeline = new ReactiveWebhookDeliveryPipeline(subscriptions, deliveries, dispatcher,
            WebhookRetryPolicy.defaultPolicy(), Clock.fixed(NOW, ZoneOffset.UTC), LEASE);
    }

    @Test
    void shouldRecordOneDeliveryPerMatchingSubscriptionWhenFanningOut() {

        final WebhookEvent event = event();
        given(subscriptions.findMatching(EVENT_TYPE, TENANT)).willReturn(flow(Flux.just(subscription())));
        given(deliveries.enqueue(subscription(), event)).willReturn(flow(Mono.just(pendingDelivery())));

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(pipeline.fanOut(event))).expectNext(1L).verifyComplete();
    }

    @Test
    void shouldMarkTheDeliveryDeliveredWhenTheEndpointAccepts() {

        givenDueDelivery(pendingDelivery());
        given(dispatcher.dispatch(subscription(), event(), SECRET))
            .willReturn(flow(Mono.just(WebhookDispatchResult.accepted(ACCEPTED))));

        drain();

        then(deliveries).should().finish(any(), stored.capture());
        assertThat(stored.getValue().status()).isEqualTo(WebhookDeliveryStatus.DELIVERED);
        assertThat(stored.getValue().nextAttemptAt()).as("an accepted delivery is never retried").isNull();
    }

    @Test
    void shouldScheduleTheBackoffRetryWhenTheEndpointRefuses() {

        givenDueDelivery(pendingDelivery());
        given(dispatcher.dispatch(subscription(), event(), SECRET))
            .willReturn(flow(Mono.just(WebhookDispatchResult.rejected(UNAVAILABLE, UNAVAILABLE_DETAIL))));

        drain();

        then(deliveries).should().finish(any(), stored.capture());
        assertThat(stored.getValue().status()).isEqualTo(WebhookDeliveryStatus.FAILED);
        // The same schedule as the blocking peer: the policy belongs to the feature, not the stack.
        assertThat(stored.getValue().nextAttemptAt()).isEqualTo(NOW.plusSeconds(FIRST_BACKOFF_SECONDS));
    }

    @Test
    void shouldDeadLetterTheDeliveryWhenTheRetryBudgetIsSpent() {

        givenDueDelivery(exhaustedDelivery());
        given(dispatcher.dispatch(subscription(), event(), SECRET))
            .willReturn(flow(Mono.just(WebhookDispatchResult.rejected(UNAVAILABLE, UNAVAILABLE_DETAIL))));

        drain();

        then(deliveries).should().finish(any(), stored.capture());
        assertThat(stored.getValue().status()).isEqualTo(WebhookDeliveryStatus.DEAD_LETTERED);
    }

    @Test
    void shouldDeadLetterTheDeliveryWhenTheSubscriptionWasRevoked() {

        given(deliveries.claimDue(NOW, LEASE_UNTIL, BATCH)).willReturn(flow(Flux.just(claimOf(pendingDelivery()))));
        given(subscriptions.find(SUBSCRIPTION_ID, TENANT)).willReturn(flow(Flux.empty()));
        given(subscriptions.secretOf(SUBSCRIPTION_ID)).willReturn(flow(Flux.empty()));
        given(deliveries.finish(any(), any())).willReturn(flow(Mono.just(true)));

        drain();

        then(deliveries).should().finish(any(), stored.capture());
        assertThat(stored.getValue().status()).isEqualTo(WebhookDeliveryStatus.DEAD_LETTERED);
    }

    private void givenDueDelivery(final WebhookDelivery delivery) {

        given(deliveries.claimDue(NOW, LEASE_UNTIL, BATCH)).willReturn(flow(Flux.just(claimOf(delivery))));
        given(subscriptions.find(SUBSCRIPTION_ID, TENANT)).willReturn(flow(Flux.just(subscription())));
        given(subscriptions.secretOf(SUBSCRIPTION_ID)).willReturn(flow(Flux.just(SECRET)));
        given(deliveries.finish(any(), any())).willReturn(flow(Mono.just(true)));
    }

    private void drain() {

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(pipeline.drain(BATCH))).expectNext(1L).verifyComplete();
    }

    @Test
    void shouldRecordTheOutcomeUnderTheClaimItWasAttemptedWithWhenDraining() {

        givenDueDelivery(pendingDelivery());
        given(dispatcher.dispatch(subscription(), event(), SECRET))
            .willReturn(flow(Mono.just(WebhookDispatchResult.accepted(ACCEPTED))));

        drain();

        // The token is what lets the store refuse an outcome from a drainer whose lease was taken over.
        then(deliveries).should().finish(eq(claimOf(pendingDelivery())), any());
    }

    @Test
    void shouldClaimAfreshOnEverySubscriptionWhenTheDrainIsResubscribed() {

        given(deliveries.claimDue(NOW, LEASE_UNTIL, BATCH)).willReturn(flow(Flux.empty()));
        final Flow.Publisher<Long> drain = pipeline.drain(BATCH);

        // A reactive @Scheduled method's publisher is re-subscribed on every tick; each tick must claim anew.
        JdkFlowAdapter.flowPublisherToFlux(drain).blockLast();
        JdkFlowAdapter.flowPublisherToFlux(drain).blockLast();

        then(deliveries).should(times(SUBSCRIPTIONS)).claimDue(NOW, LEASE_UNTIL, BATCH);
    }

    private static WebhookClaim claimOf(final WebhookDelivery delivery) {

        return new WebhookClaim(delivery, TOKEN);
    }

    private static <T> Flow.Publisher<T> flow(final Publisher<T> publisher) {

        return JdkFlowAdapter.publisherToFlowPublisher(publisher);
    }

    private static WebhookSubscription subscription() {

        return new WebhookSubscription(SUBSCRIPTION_ID, ENDPOINT, List.of(EVENT_TYPE), TENANT, true, null, NOW);
    }

    private static WebhookEvent event() {

        return new WebhookEvent("evt_1", EVENT_TYPE, EntityRef.of("Order", "42"), "{}", TENANT, NOW);
    }

    private static WebhookDelivery pendingDelivery() {

        return new WebhookDelivery(DELIVERY_ID, SUBSCRIPTION_ID, event(),
            new WebhookAttempt(WebhookDeliveryStatus.PENDING, 0, NOW, null, null), NOW);
    }

    private static WebhookDelivery exhaustedDelivery() {

        return new WebhookDelivery(DELIVERY_ID, SUBSCRIPTION_ID, event(), new WebhookAttempt(
            WebhookDeliveryStatus.FAILED, ATTEMPTS_BEFORE_LAST, NOW, UNAVAILABLE, UNAVAILABLE_DETAIL), NOW);
    }
}
