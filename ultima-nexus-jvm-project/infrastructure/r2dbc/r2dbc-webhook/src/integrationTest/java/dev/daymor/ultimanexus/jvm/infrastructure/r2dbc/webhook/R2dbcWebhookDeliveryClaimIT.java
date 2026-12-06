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
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.EventPayload;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookClaim;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving the reactive delivery store's
 * claim keeps one delivery with one drainer, against a real PostgreSQL
 * database over R2DBC.
 *
 * <p>
 * The races here are decided by the database, so only a real one can show
 * them: two drainers running at once never send one delivery twice, a claim
 * still held is not handed out again, and a drainer whose lease lapsed and
 * was taken over cannot overwrite the new holder's outcome. It also proves
 * the shared claim statement is accepted by the R2DBC driver.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcWebhookDeliveryClaimIT {

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:alpine");

    /** The tenant the stored subscriptions belong to. */
    private static final String TENANT = "acme";

    /** The event type the subscriptions want. */
    private static final String EVENT_TYPE = "Order.CREATED";

    /** The endpoint deliveries are POSTed to. */
    private static final URI ENDPOINT = URI.create("https://consumer.example.com/hooks");

    /** How many deliveries the concurrent drainers share. */
    private static final int DELIVERIES = 40;

    /** How many deliveries one drain pass claims, small so the two drainers contend over many passes. */
    private static final int PASS_SIZE = 4;

    /** What a drain pass reports when nothing was due. */
    private static final long NOTHING_ATTEMPTED = 0L;

    /** How long a claim is held. */
    private static final Duration LEASE = Duration.ofMinutes(2);

    /** A lease short enough to have lapsed by the time the next claim runs. */
    private static final Duration SHORT_LEASE = Duration.ofSeconds(1);

    /** How far after the first claim the take-over claim runs, past the short lease. */
    private static final Duration AFTER_LAPSE = Duration.ofSeconds(5);

    /** How long one simulated send takes, so the drainers' attempts overlap. */
    private static final Duration SEND_TIME = Duration.ofMillis(5);

    /** How long a blocking read of a publisher may take. */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(60);

    /** The status the simulated endpoint accepts every delivery with. */
    private static final int ACCEPTED = 204;

    /** The registry the pipelines resolve endpoints through, over the live container. */
    private R2dbcWebhookSubscriptionStore subscriptions;

    /** The delivery record under test, over the live container. */
    private R2dbcWebhookDeliveryStore deliveries;

    @BeforeAll
    static void startContainer() {

        POSTGRES.start();
    }

    @AfterAll
    static void stopContainer() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        final ConnectionFactory connectionFactory = ConnectionFactories.get("r2dbc:postgresql://"
            + POSTGRES.getUsername()
            + ":"
            + POSTGRES.getPassword()
            + "@"
            + POSTGRES.getHost()
            + ":"
            + POSTGRES.getFirstMappedPort()
            + "/"
            + POSTGRES.getDatabaseName());
        new ReactiveWebhookSchemaInitializer(connectionFactory).afterSingletonsInstantiated();
        final DatabaseClient client = DatabaseClient.create(connectionFactory);
        client.sql("DELETE FROM webhook_delivery").fetch().rowsUpdated().block(READ_TIMEOUT);
        client.sql("DELETE FROM webhook_subscription").fetch().rowsUpdated().block(READ_TIMEOUT);
        final WebhookCredentialFactory credentials = new WebhookCredentialFactory();
        subscriptions = new R2dbcWebhookSubscriptionStore(client, credentials, Clock.systemUTC());
        deliveries = new R2dbcWebhookDeliveryStore(client, credentials);
    }

    @Test
    void shouldSendEveryDeliveryExactlyOnceWhenTwoDrainersRunConcurrently() {

        enqueue(DELIVERIES);
        final Map<String, Integer> sends = new ConcurrentHashMap<>();

        Mono.when(drainUntilIdle(sends), drainUntilIdle(sends)).block(READ_TIMEOUT);

        // Every delivery reached the endpoint, and none reached it twice.
        assertThat(sends.values()).hasSize(DELIVERIES).containsOnly(1);
    }

    @Test
    void shouldNotHandOutTheDeliveryAgainWhileItsClaimIsHeld() {

        enqueue(1);
        final Instant now = Instant.now();
        claim(now, LEASE);

        assertThat(claim(now, LEASE)).isEmpty();
    }

    @Test
    void shouldCountTheLapsedClaimAsAnAttemptWhenAnotherDrainerTakesItOver() {

        enqueue(1);
        final Instant now = Instant.now();
        claim(now, SHORT_LEASE);

        final List<WebhookClaim> takenOver = claim(now.plus(AFTER_LAPSE), LEASE);

        // Counting it is what lets a delivery that keeps stopping its drainer eventually be given up.
        assertThat(takenOver).singleElement().extracting(taken -> taken.delivery().attempts()).isEqualTo(1);
    }

    @Test
    void shouldRefuseTheOutcomeOfTheDrainerWhoseLeaseWasTakenOver() {

        enqueue(1);
        final Instant now = Instant.now();
        final WebhookClaim lapsed = claim(now, SHORT_LEASE).getFirst();
        claim(now.plus(AFTER_LAPSE), LEASE);

        assertThat(finish(lapsed)).isFalse();
    }

    @Test
    void shouldRecordTheOutcomeOfTheDrainerHoldingTheClaim() {

        enqueue(1);
        final Instant now = Instant.now();
        final WebhookClaim lapsed = claim(now, SHORT_LEASE).getFirst();
        final WebhookClaim current = claim(now.plus(AFTER_LAPSE), LEASE).getFirst();
        finish(lapsed);

        assertThat(finish(current)).isTrue();
    }

    private Mono<Void> drainUntilIdle(final Map<String, Integer> sends) {

        final ReactiveWebhookDispatchPort dispatcher = (
            subscription, event,
            secret) -> ReactorFlow.toFlow(Mono.fromCallable(() -> sends.merge(event.id(), 1, Integer::sum))
                .delayElement(SEND_TIME)
                .thenReturn(WebhookDispatchResult.accepted(ACCEPTED)));
        final ReactiveWebhookDeliveryPipeline pipeline = new ReactiveWebhookDeliveryPipeline(subscriptions, deliveries,
            dispatcher, WebhookRetryPolicy.defaultPolicy(), Clock.systemUTC(), LEASE);
        return Mono.defer(() -> ReactorFlow.toMono(pipeline.drain(PASS_SIZE)))
            .repeat()
            .takeUntil(attempted -> attempted == NOTHING_ATTEMPTED)
            .subscribeOn(Schedulers.boundedElastic())
            .then();
    }

    private List<WebhookClaim> claim(final Instant now, final Duration lease) {

        return ReactorFlow.toFlux(deliveries.claimDue(now, now.plus(lease), DELIVERIES))
            .collectList()
            .blockOptional(READ_TIMEOUT)
            .orElseThrow();
    }

    private boolean finish(final WebhookClaim claim) {

        return ReactorFlow.toMono(deliveries.finish(claim, claim.delivery().delivered(ACCEPTED)))
            .blockOptional(READ_TIMEOUT)
            .orElseThrow();
    }

    private void enqueue(final int count) {

        final WebhookSubscription subscription
            = ReactorFlow.toMono(subscriptions.register(ENDPOINT, List.of(EVENT_TYPE), TENANT, null))
                .blockOptional(READ_TIMEOUT)
                .orElseThrow()
                .subscription();

        for (int index = 0; index < count; index++) {

            final WebhookEvent event = WebhookEvent.of("evt-" + index + "-" + System.nanoTime(), EVENT_TYPE,
                EntityRef.of("Order", String.valueOf(index)), EventPayload.of("{}", TENANT));
            ReactorFlow.toMono(deliveries.enqueue(subscription, event)).block(READ_TIMEOUT);
        }
    }
}
