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
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRegistration;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link JdbcWebhookSubscriptionStore}.
 *
 * <p>
 * These cover the store's own decisions — what it passes to SQL and what it
 * returns. Whether the statements themselves are correct against a real
 * database is an integration concern, verified against a container rather
 * than a mocked template.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JdbcWebhookSubscriptionStoreTest {

    /** The tenant the subscriptions belong to. */
    private static final String TENANT = "acme";

    /** The endpoint deliveries are POSTed to. */
    private static final URI ENDPOINT = URI.create("https://consumer.example.com/hooks");

    /** The event type the subscription wants. */
    private static final String EVENT_TYPE = "Order.CREATED";

    /** The subscription identifier used in the update cases. */
    private static final String SUBSCRIPTION_ID = "sub_1";

    /** The prefix the specification requires on every signing secret. */
    private static final String SECRET_PREFIX = "whsec_";

    /** The instant the store's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The template the store runs statements through. */
    @Mock
    private JdbcTemplate jdbcTemplate;

    /** The store under test. */
    private JdbcWebhookSubscriptionStore store;

    @BeforeEach
    void setUp() {

        store = new JdbcWebhookSubscriptionStore(jdbcTemplate, new WebhookCredentialFactory(),
            Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void shouldReturnTheSecretExactlyOnceWhenRegistering() {

        final WebhookRegistration registration = store.register(ENDPOINT, List.of(EVENT_TYPE), TENANT, null);

        // The secret is disclosed here and nowhere else, so a reader with database access cannot steal it later.
        assertThat(registration.secret()).startsWith(SECRET_PREFIX);
        assertThat(registration.subscription().endpoint()).isEqualTo(ENDPOINT);
    }

    @Test
    void shouldStoreTheSubscriptionAsActiveWhenRegistering() {

        final WebhookRegistration registration = store.register(ENDPOINT, List.of(EVENT_TYPE), TENANT, null);

        assertThat(registration.subscription().accepts(EVENT_TYPE)).isTrue();
    }

    @Test
    void shouldMintTheDistinctSecretForEachSubscriptionWhenRegistering() {

        final WebhookRegistration first = store.register(ENDPOINT, List.of(EVENT_TYPE), TENANT, null);
        final WebhookRegistration second = store.register(ENDPOINT, List.of(EVENT_TYPE), TENANT, null);

        // Per-subscription secrets are what stop one consumer's leaked secret forging another's deliveries.
        assertThat(first.secret()).isNotEqualTo(second.secret());
    }

    @Test
    void shouldReportNoSecretWhenRotatingAnUnknownSubscription() {

        given(jdbcTemplate.update(anyString(), any(), any(), any())).willReturn(0);

        final Optional<String> rotated = store.rotateSecret(SUBSCRIPTION_ID, TENANT);

        assertThat(rotated).isEmpty();
    }

    @Test
    void shouldReturnTheNewSecretWhenRotatingAnOwnedSubscription() {

        given(jdbcTemplate.update(anyString(), any(), any(), any())).willReturn(1);

        final Optional<String> rotated = store.rotateSecret(SUBSCRIPTION_ID, TENANT);

        assertThat(rotated).isPresent();
        assertThat(rotated.orElseThrow()).startsWith(SECRET_PREFIX);
    }

    @Test
    void shouldScopeTheDeleteToTheOwningTenantWhenRemoving() {

        given(jdbcTemplate.update(anyString(), eq(SUBSCRIPTION_ID), eq(TENANT))).willReturn(1);

        final boolean removed = store.delete(SUBSCRIPTION_ID, TENANT);

        assertThat(removed).isTrue();
        // The tenant travels in the WHERE clause, so one tenant cannot delete another's endpoint.
        then(jdbcTemplate).should().update(anyString(), eq(SUBSCRIPTION_ID), eq(TENANT));
    }

    @Test
    void shouldReportNothingRemovedWhenTheSubscriptionBelongsToAnotherTenant() {

        given(jdbcTemplate.update(anyString(), eq(SUBSCRIPTION_ID), eq(TENANT))).willReturn(0);

        assertThat(store.delete(SUBSCRIPTION_ID, TENANT)).isFalse();
    }
}
