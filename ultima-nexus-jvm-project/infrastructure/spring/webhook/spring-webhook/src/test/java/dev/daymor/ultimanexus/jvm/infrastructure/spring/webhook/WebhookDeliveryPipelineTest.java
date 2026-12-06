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

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.EventPayload;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookClaim;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryStatus;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscriptionPort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.times;

/**
 * Unit tests for {@link WebhookDeliveryPipeline}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class WebhookDeliveryPipelineTest {

    /** The subscription the deliveries target. */
    private static final String SUBSCRIPTION_ID = "sub_1";

    /** The delivery under test. */
    private static final String DELIVERY_ID = "dlv_1";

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

    /** The batch size the drain requests. */
    private static final int BATCH = 10;

    /** How long a claim is held. */
    private static final Duration LEASE = Duration.ofMinutes(2);

    /** When a claim taken at {@link #NOW} lapses. */
    private static final Instant LEASE_UNTIL = NOW.plus(LEASE);

    /** The token every claim in these tests is held under. */
    private static final String TOKEN = "claim-1";

    /** A small number of deliveries, below the batch size. */
    private static final int TWO = 2;

    /** How many deliveries one claim takes: one, so the lease covers a single attempt. */
    private static final int ONE = 1;

    /** The detail a refusing endpoint reports. */
    private static final String UNAVAILABLE_DETAIL = "unavailable";

    /** The default policy's wait before the second attempt. */
    private static final long FIRST_BACKOFF_SECONDS = 30L;

    /** An attempt count one short of the default policy's budget. */
    private static final int ATTEMPTS_BEFORE_LAST = 5;

    /** The registry the pipeline reads subscriptions from. */
    @Mock
    private WebhookSubscriptionPort subscriptions;

    /** The record the pipeline writes deliveries to. */
    @Mock
    private WebhookDeliveryPort deliveries;

    /** The dispatcher performing one attempt. */
    @Mock
    private WebhookDispatchPort dispatcher;

    /** Captures the delivery the pipeline stores after an attempt. */
    @Captor
    private ArgumentCaptor<WebhookDelivery> stored;

    /** The pipeline under test. */
    private WebhookDeliveryPipeline pipeline;

    @BeforeEach
    void setUp() {

        pipeline = new WebhookDeliveryPipeline(subscriptions, deliveries, dispatcher,
            WebhookRetryPolicy.defaultPolicy(), Clock.fixed(NOW, ZoneOffset.UTC), LEASE);
    }

    @Test
    void shouldRecordOneDeliveryPerMatchingSubscriptionWhenFanningOut() {

        final WebhookEvent event = event();
        given(subscriptions.findMatching(EVENT_TYPE, TENANT)).willReturn(List.of(subscription()));

        final int recorded = pipeline.fanOut(event);

        assertThat(recorded).isEqualTo(1);
        then(deliveries).should().enqueue(subscription(), event);
    }

    @Test
    void shouldRecordNothingWhenNoSubscriptionWantsTheEvent() {

        given(subscriptions.findMatching(EVENT_TYPE, TENANT)).willReturn(List.of());

        final int recorded = pipeline.fanOut(event());

        assertThat(recorded).isZero();
        then(deliveries).shouldHaveNoMoreInteractions();
    }

    @Test
    void shouldOnlyConsultTheRaisingTenantWhenFanningOut() {

        given(subscriptions.findMatching(EVENT_TYPE, TENANT)).willReturn(List.of());

        pipeline.fanOut(event());

        // Passing the tenant through is what stops one tenant's event reaching another tenant's endpoint.
        then(subscriptions).should().findMatching(EVENT_TYPE, TENANT);
    }

    @Test
    void shouldMarkTheDeliveryDeliveredWhenTheEndpointAccepts() {

        givenResolvableSubscription();
        given(dispatcher.dispatch(subscription(), event(), SECRET))
            .willReturn(WebhookDispatchResult.accepted(ACCEPTED));
        given(deliveries.claimDue(NOW, LEASE_UNTIL, ONE)).willReturn(List.of(claimOf(pendingDelivery())))
            .willReturn(List.of());

        pipeline.drain(BATCH);

        then(deliveries).should().finish(eq(claimOf(pendingDelivery())), stored.capture());
        assertThat(stored.getValue().status()).isEqualTo(WebhookDeliveryStatus.DELIVERED);
        assertThat(stored.getValue().nextAttemptAt()).as("an accepted delivery is never retried").isNull();
    }

    @Test
    void shouldScheduleTheBackoffRetryWhenTheEndpointRefuses() {

        givenResolvableSubscription();
        given(dispatcher.dispatch(subscription(), event(), SECRET))
            .willReturn(WebhookDispatchResult.rejected(UNAVAILABLE, UNAVAILABLE_DETAIL));
        given(deliveries.claimDue(NOW, LEASE_UNTIL, ONE)).willReturn(List.of(claimOf(pendingDelivery())))
            .willReturn(List.of());

        pipeline.drain(BATCH);

        then(deliveries).should().finish(eq(claimOf(pendingDelivery())), stored.capture());
        assertThat(stored.getValue().status()).isEqualTo(WebhookDeliveryStatus.FAILED);
        assertThat(stored.getValue().nextAttemptAt()).isEqualTo(NOW.plusSeconds(FIRST_BACKOFF_SECONDS));
    }

    @Test
    void shouldDeadLetterTheDeliveryWhenTheRetryBudgetIsSpent() {

        givenResolvableSubscription();
        given(dispatcher.dispatch(subscription(), event(), SECRET))
            .willReturn(WebhookDispatchResult.rejected(UNAVAILABLE, UNAVAILABLE_DETAIL));
        given(deliveries.claimDue(NOW, LEASE_UNTIL, ONE)).willReturn(List.of(claimOf(exhaustedDelivery())))
            .willReturn(List.of());

        pipeline.drain(BATCH);

        then(deliveries).should().finish(eq(claimOf(exhaustedDelivery())), stored.capture());
        // Stopping is what keeps a permanently broken endpoint from consuming delivery capacity forever.
        assertThat(stored.getValue().status()).isEqualTo(WebhookDeliveryStatus.DEAD_LETTERED);
        assertThat(stored.getValue().nextAttemptAt()).isNull();
    }

    @Test
    void shouldDeadLetterTheDeliveryWhenTheSubscriptionWasRevoked() {

        given(subscriptions.find(SUBSCRIPTION_ID, TENANT)).willReturn(Optional.empty());
        given(subscriptions.secretOf(SUBSCRIPTION_ID)).willReturn(Optional.empty());
        given(deliveries.claimDue(NOW, LEASE_UNTIL, ONE)).willReturn(List.of(claimOf(pendingDelivery())))
            .willReturn(List.of());

        pipeline.drain(BATCH);

        then(deliveries).should().finish(eq(claimOf(pendingDelivery())), stored.capture());
        assertThat(stored.getValue().status()).isEqualTo(WebhookDeliveryStatus.DEAD_LETTERED);
        assertThat(stored.getValue().lastError()).contains(SUBSCRIPTION_ID);
    }

    @Test
    void shouldNotDispatchWhenNothingIsDue() {

        given(deliveries.claimDue(NOW, LEASE_UNTIL, ONE)).willReturn(List.of());

        final int attempted = pipeline.drain(BATCH);

        assertThat(attempted).isZero();
        then(dispatcher).shouldHaveNoInteractions();
    }

    @Test
    void shouldClaimDeliveriesSinglyUntilNoneIsDueWhenDraining() {

        givenResolvableSubscription();
        given(dispatcher.dispatch(subscription(), event(), SECRET))
            .willReturn(WebhookDispatchResult.accepted(ACCEPTED));
        given(deliveries.claimDue(NOW, LEASE_UNTIL, ONE)).willReturn(List.of(claimOf(pendingDelivery())))
            .willReturn(List.of(claimOf(pendingDelivery())))
            .willReturn(List.of());

        final int attempted = pipeline.drain(BATCH);

        assertThat(attempted).isEqualTo(TWO);
    }

    @Test
    void shouldStopAtTheBatchSizeWhenMoreDeliveriesAreDue() {

        givenResolvableSubscription();
        given(dispatcher.dispatch(subscription(), event(), SECRET))
            .willReturn(WebhookDispatchResult.accepted(ACCEPTED));
        given(deliveries.claimDue(NOW, LEASE_UNTIL, ONE)).willReturn(List.of(claimOf(pendingDelivery())));

        pipeline.drain(TWO);

        // One claim per attempt: stopping at the batch size leaves the rest unclaimed for the next pass or instance.
        then(deliveries).should(times(TWO)).claimDue(NOW, LEASE_UNTIL, ONE);
    }

    private void givenResolvableSubscription() {

        given(subscriptions.find(SUBSCRIPTION_ID, TENANT)).willReturn(Optional.of(subscription()));
        given(subscriptions.secretOf(SUBSCRIPTION_ID)).willReturn(Optional.of(SECRET));
    }

    private static WebhookClaim claimOf(final WebhookDelivery delivery) {

        return new WebhookClaim(delivery, TOKEN);
    }

    private static WebhookSubscription subscription() {

        return new WebhookSubscription(SUBSCRIPTION_ID, ENDPOINT, List.of(EVENT_TYPE), TENANT, true, null, NOW);
    }

    private static WebhookEvent event() {

        return new WebhookEvent("evt_1", EVENT_TYPE, EntityRef.of("Order", "42"), EventPayload.of("{}", TENANT).body(),
            TENANT, NOW);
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
