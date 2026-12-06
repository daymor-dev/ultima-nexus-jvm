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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.jpa;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.LockSupport;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.EventPayload;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookClaim;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDispatchResult;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookDeliveryPipeline;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving the relational delivery store's
 * claim keeps one delivery with one drainer, against a real PostgreSQL
 * database.
 *
 * <p>
 * The races here are decided by the database, so only a real one can show
 * them: two drainers running at once never send one delivery twice, a claim
 * still held is not handed out again, and a drainer whose lease lapsed and
 * was taken over cannot overwrite the new holder's outcome.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcWebhookDeliveryClaimIT {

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

    /** How many drainers run at once. */
    private static final int DRAINERS = 2;

    /** How long a claim is held. */
    private static final Duration LEASE = Duration.ofMinutes(2);

    /** A lease short enough to have lapsed by the time the next claim runs. */
    private static final Duration SHORT_LEASE = Duration.ofSeconds(1);

    /** How far after the first claim the take-over claim runs, past the short lease. */
    private static final Duration AFTER_LAPSE = Duration.ofSeconds(5);

    /** How long one simulated send takes, so the drainers' attempts overlap. */
    private static final Duration SEND_TIME = Duration.ofMillis(5);

    /** How long the concurrent drain may take before the test fails. */
    private static final long DRAIN_TIMEOUT_SECONDS = 60L;

    /** The status the simulated endpoint accepts every delivery with. */
    private static final int ACCEPTED = 204;

    /** The registry the pipelines resolve endpoints through, over the live container. */
    private JdbcWebhookSubscriptionStore subscriptions;

    /** The delivery record under test, over the live container. */
    private JdbcWebhookDeliveryStore deliveries;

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

        final DriverManagerDataSource dataSource
            = new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        new WebhookSchemaInitializer(dataSource).afterSingletonsInstantiated();
        final JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.update("DELETE FROM webhook_delivery");
        jdbcTemplate.update("DELETE FROM webhook_subscription");
        final WebhookCredentialFactory credentials = new WebhookCredentialFactory();
        subscriptions = new JdbcWebhookSubscriptionStore(jdbcTemplate, credentials, Clock.systemUTC());
        deliveries = new JdbcWebhookDeliveryStore(JdbcClient.create(dataSource), credentials);
    }

    @Test
    void shouldSendEveryDeliveryExactlyOnceWhenTwoDrainersRunConcurrently()
        throws InterruptedException, ExecutionException, TimeoutException {

        enqueue(DELIVERIES);
        final Map<String, Integer> sends = new ConcurrentHashMap<>();
        final CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(DRAINERS)) {

            final List<Future<Integer>> drained = List.of(executor.submit(() -> drainAfter(start, sends)),
                executor.submit(() -> drainAfter(start, sends)));
            start.countDown();

            for (final Future<Integer> drainer: drained) {

                drainer.get(DRAIN_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
        }

        // Every delivery reached the endpoint, and none reached it twice.
        assertThat(sends.values()).hasSize(DELIVERIES).containsOnly(1);
    }

    @Test
    void shouldNotHandOutTheDeliveryAgainWhileItsClaimIsHeld() {

        enqueue(1);
        final Instant now = Instant.now();
        deliveries.claimDue(now, now.plus(LEASE), DELIVERIES);

        assertThat(deliveries.claimDue(now, now.plus(LEASE), DELIVERIES)).isEmpty();
    }

    @Test
    void shouldCountTheLapsedClaimAsAnAttemptWhenAnotherDrainerTakesItOver() {

        enqueue(1);
        final Instant now = Instant.now();
        deliveries.claimDue(now, now.plus(SHORT_LEASE), DELIVERIES);

        final List<WebhookClaim> takenOver = takeOver(now);

        // Counting it is what lets a delivery that keeps stopping its drainer eventually be given up.
        assertThat(takenOver).singleElement().extracting(claim -> claim.delivery().attempts()).isEqualTo(1);
    }

    @Test
    void shouldRefuseTheOutcomeOfTheDrainerWhoseLeaseWasTakenOver() {

        enqueue(1);
        final Instant now = Instant.now();
        final WebhookClaim lapsed = deliveries.claimDue(now, now.plus(SHORT_LEASE), DELIVERIES).getFirst();
        takeOver(now);

        assertThat(deliveries.finish(lapsed, lapsed.delivery().delivered(ACCEPTED))).isFalse();
    }

    @Test
    void shouldRecordTheOutcomeOfTheDrainerHoldingTheClaim() {

        enqueue(1);
        final Instant now = Instant.now();
        final WebhookClaim lapsed = deliveries.claimDue(now, now.plus(SHORT_LEASE), DELIVERIES).getFirst();
        final WebhookClaim current = takeOver(now).getFirst();
        deliveries.finish(lapsed, lapsed.delivery().delivered(ACCEPTED));

        assertThat(deliveries.finish(current, current.delivery().delivered(ACCEPTED))).isTrue();
    }

    private List<WebhookClaim> takeOver(final Instant firstClaim) {

        final Instant later = firstClaim.plus(AFTER_LAPSE);
        return deliveries.claimDue(later, later.plus(LEASE), DELIVERIES);
    }

    private int drainAfter(final CountDownLatch start, final Map<String, Integer> sends) throws InterruptedException {

        final WebhookDispatchPort dispatcher = (subscription, event, secret) -> {

            sends.merge(event.id(), 1, Integer::sum);
            LockSupport.parkNanos(SEND_TIME.toNanos());
            return WebhookDispatchResult.accepted(ACCEPTED);
        };
        final WebhookDeliveryPipeline pipeline = new WebhookDeliveryPipeline(subscriptions, deliveries, dispatcher,
            WebhookRetryPolicy.defaultPolicy(), Clock.systemUTC(), LEASE);
        start.await();
        return pipeline.drain(DELIVERIES);
    }

    private void enqueue(final int count) {

        final WebhookSubscription subscription
            = subscriptions.register(ENDPOINT, List.of(EVENT_TYPE), TENANT, null).subscription();

        for (int index = 0; index < count; index++) {

            deliveries.enqueue(subscription, WebhookEvent.of("evt-" + index + "-" + System.nanoTime(), EVENT_TYPE,
                EntityRef.of("Order", String.valueOf(index)), EventPayload.of("{}", TENANT)));
        }
    }
}
