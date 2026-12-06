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
import java.util.Optional;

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
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDelivery;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookDeliveryStatus;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRegistration;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSubscription;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers integration test proving the managed-webhook stores
 * round-trip against a real PostgreSQL database.
 *
 * <p>
 * What matters here is what a mocked template cannot show: that the schema
 * script runs, that the SQL is accepted — including the {@code FOR UPDATE
 * SKIP LOCKED} claim the delivery drain depends on — and that a delivery
 * with no status or schedule reads back as absent rather than as zero.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcWebhookStoreIT {

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:alpine");

    /** The tenant the stored subscriptions belong to. */
    private static final String TENANT = "acme";

    /** A second tenant, proving the isolation boundary holds. */
    private static final String OTHER_TENANT = "globex";

    /** The event type the subscriptions want. */
    private static final String EVENT_TYPE = "Order.CREATED";

    /** The endpoint deliveries are POSTed to. */
    private static final URI ENDPOINT = URI.create("https://consumer.example.com/hooks");

    /** How many due deliveries a drain pass claims. */
    private static final int BATCH = 10;

    /** The status a temporarily unavailable endpoint returns. */
    private static final int UNAVAILABLE = 503;

    /** A schedule far enough ahead that the drain must pass the delivery over. */
    private static final long FAR_FUTURE_SECONDS = 3600L;

    /** A window wide enough that a due delivery is claimed. */
    private static final long DUE_WINDOW_SECONDS = 60L;

    /** How long a claim is held. */
    private static final Duration LEASE = Duration.ofMinutes(2);

    /** The detail recorded when an endpoint cannot be reached. */
    private static final String REFUSED = "connection refused";

    /** The detail recorded when a delivery is abandoned. */
    private static final String GAVE_UP = "gave up";

    /** The registry under test, over the live container. */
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
    void shouldRoundTripTheSubscriptionWhenRegistered() {

        final WebhookRegistration registration = register(TENANT);

        final Optional<WebhookSubscription> found = subscriptions.find(registration.subscription().id(), TENANT);

        assertThat(found).isPresent();
        assertThat(found.orElseThrow().endpoint()).isEqualTo(ENDPOINT);
        assertThat(found.orElseThrow().eventTypes()).containsExactly(EVENT_TYPE);
    }

    @Test
    void shouldHideTheSubscriptionFromAnotherTenantWhenReading() {

        final WebhookRegistration registration = register(TENANT);

        // The tenant column is the isolation boundary, so a foreign read must find nothing at all.
        assertThat(subscriptions.find(registration.subscription().id(), OTHER_TENANT)).isEmpty();
        assertThat(subscriptions.findAll(OTHER_TENANT)).isEmpty();
    }

    @Test
    void shouldMatchOnlyTheWantedEventTypeWhenPublishing() {

        register(TENANT);

        assertThat(subscriptions.findMatching(EVENT_TYPE, TENANT)).hasSize(1);
        assertThat(subscriptions.findMatching("Order.DELETED", TENANT)).isEmpty();
    }

    @Test
    void shouldNotMatchTheEventTypeThatMerelySharesThePrefixWhenPublishing() {

        register(TENANT);

        // Matching in memory rather than with a LIKE is what stops "Order.CREATED_DRAFT" reaching a subscriber
        // that only asked for "Order.CREATED".
        assertThat(subscriptions.findMatching("Order.CREATED_DRAFT", TENANT)).isEmpty();
    }

    @Test
    void shouldReplaceTheSecretWhenRotated() {

        final WebhookRegistration registration = register(TENANT);
        final String original = registration.secret();

        final Optional<String> rotated = subscriptions.rotateSecret(registration.subscription().id(), TENANT);

        assertThat(rotated).isPresent();
        assertThat(rotated.orElseThrow()).isNotEqualTo(original);
        assertThat(subscriptions.secretOf(registration.subscription().id())).contains(rotated.orElseThrow());
    }

    @Test
    void shouldClaimTheDueDeliveryWhenDraining() {

        final WebhookRegistration registration = register(TENANT);
        deliveries.enqueue(registration.subscription(), event());

        // Exercises the claiming UPDATE ... FOR UPDATE SKIP LOCKED ... RETURNING against a real database: a syntax
        // the driver rejects would make every drain pass fail at runtime while a mocked template stayed green.
        final List<WebhookClaim> due = claimDue(Instant.now().plusSeconds(DUE_WINDOW_SECONDS));

        assertThat(due).singleElement()
            .extracting(claim -> claim.delivery().status())
            .isEqualTo(WebhookDeliveryStatus.PENDING);
    }

    @Test
    void shouldNotClaimTheDeliveryWhenItsNextAttemptIsStillInTheFuture() {

        final WebhookRegistration registration = register(TENANT);
        final WebhookDelivery pending = deliveries.enqueue(registration.subscription(), event());
        final WebhookClaim claim = claimOne();
        deliveries.finish(claim,
            pending.failed(UNAVAILABLE, "unavailable", Instant.now().plusSeconds(FAR_FUTURE_SECONDS)));

        assertThat(claimDue(Instant.now())).isEmpty();
    }

    @Test
    void shouldReadBackTheAbsentStatusAsAbsentWhenTheEndpointWasUnreachable() {

        final WebhookRegistration registration = register(TENANT);
        final WebhookDelivery pending = deliveries.enqueue(registration.subscription(), event());
        deliveries.finish(claimOne(), pending.failed(null, REFUSED, Instant.now().minusSeconds(1)));

        final Optional<WebhookDelivery> stored = deliveries.find(pending.id(), TENANT);

        // Absent rather than zero: reading a null column through getInt would report a status the endpoint never
        // returned, and an operator would be chasing a response that never happened.
        assertThat(stored).get()
            .extracting(WebhookDelivery::lastStatusCode, WebhookDelivery::lastError)
            .containsExactly(null, REFUSED);
    }

    @Test
    void shouldStopSchedulingWhenTheDeliveryIsDeadLettered() {

        final WebhookRegistration registration = register(TENANT);
        final WebhookDelivery pending = deliveries.enqueue(registration.subscription(), event());
        deliveries.finish(claimOne(), pending.deadLettered(UNAVAILABLE, GAVE_UP));

        assertThat(claimDue(Instant.now().plusSeconds(FAR_FUTURE_SECONDS))).isEmpty();
    }

    @Test
    void shouldMakeTheDeliveryDueAgainWhenReplayed() {

        final WebhookRegistration registration = register(TENANT);
        final WebhookDelivery pending = deliveries.enqueue(registration.subscription(), event());
        deliveries.finish(claimOne(), pending.deadLettered(UNAVAILABLE, GAVE_UP));

        final Optional<WebhookDelivery> requeued = deliveries.replay(pending.id(), TENANT);

        // The budget restarts, because the reason to replay is that the endpoint has been fixed.
        assertThat(requeued).get()
            .extracting(WebhookDelivery::status, WebhookDelivery::attempts)
            .containsExactly(WebhookDeliveryStatus.PENDING, 0);
    }

    @Test
    void shouldMakeTheReplayedDeliveryClaimableWhenReplayed() {

        final WebhookRegistration registration = register(TENANT);
        final WebhookDelivery pending = deliveries.enqueue(registration.subscription(), event());
        deliveries.finish(claimOne(), pending.deadLettered(UNAVAILABLE, GAVE_UP));
        deliveries.replay(pending.id(), TENANT);

        assertThat(claimDue(Instant.now().plusSeconds(DUE_WINDOW_SECONDS))).hasSize(1);
    }

    @Test
    void shouldRefuseToReplayAnotherTenantsDeliveryWhenRequested() {

        final WebhookRegistration registration = register(TENANT);
        final WebhookDelivery pending = deliveries.enqueue(registration.subscription(), event());

        assertThat(deliveries.replay(pending.id(), OTHER_TENANT)).isEmpty();
    }

    @Test
    void shouldEndDeliveriesWhenTheSubscriptionIsRevoked() {

        final WebhookRegistration registration = register(TENANT);

        assertThat(subscriptions.delete(registration.subscription().id(), TENANT)).isTrue();
        assertThat(subscriptions.findMatching(EVENT_TYPE, TENANT)).isEmpty();
    }

    private WebhookClaim claimOne() {

        return claimDue(Instant.now().plusSeconds(DUE_WINDOW_SECONDS)).getFirst();
    }

    private List<WebhookClaim> claimDue(final Instant now) {

        return deliveries.claimDue(now, now.plus(LEASE), BATCH);
    }

    private WebhookRegistration register(final String tenant) {

        return subscriptions.register(ENDPOINT, List.of(EVENT_TYPE), tenant, null);
    }

    private static WebhookEvent event() {

        return WebhookEvent.of("evt-" + System.nanoTime(), EVENT_TYPE, EntityRef.of("Order", "42"),
            EventPayload.of("{}", TENANT));
    }
}
