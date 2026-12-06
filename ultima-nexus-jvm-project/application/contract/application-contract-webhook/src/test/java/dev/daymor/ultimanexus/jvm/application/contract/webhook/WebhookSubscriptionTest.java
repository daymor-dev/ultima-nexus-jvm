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

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link WebhookSubscription}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookSubscriptionTest {

    /** The endpoint the test subscriptions deliver to. */
    private static final URI ENDPOINT = URI.create("https://consumer.example.com/hooks");

    /** The event type the test subscriptions are asked about. */
    private static final String CREATED = "Order.CREATED";

    /** An event type the narrowed subscriptions do not want. */
    private static final String DELETED = "Order.DELETED";

    /** The identifier every test subscription carries. */
    private static final String SUBSCRIPTION_ID = "sub_1";

    /** The tenant every test subscription belongs to. */
    private static final String TENANT = "acme";

    @Test
    void shouldAcceptTheEventWhenItsTypeIsWanted() {

        final WebhookSubscription subscription
            = WebhookSubscription.of(SUBSCRIPTION_ID, ENDPOINT, List.of(CREATED), TENANT);

        assertThat(subscription.accepts(CREATED)).isTrue();
    }

    @Test
    void shouldRejectTheEventWhenItsTypeIsNotWanted() {

        final WebhookSubscription subscription
            = WebhookSubscription.of(SUBSCRIPTION_ID, ENDPOINT, List.of(CREATED), TENANT);

        assertThat(subscription.accepts(DELETED)).isFalse();
    }

    @Test
    void shouldAcceptEveryEventWhenNoTypeIsNarrowed() {

        final WebhookSubscription subscription = WebhookSubscription.of(SUBSCRIPTION_ID, ENDPOINT, List.of(), TENANT);

        assertThat(subscription.accepts("Anything.HAPPENED")).isTrue();
    }

    @Test
    void shouldAcceptNothingWhenTheSubscriptionIsInactive() {

        final WebhookSubscription subscription
            = new WebhookSubscription(SUBSCRIPTION_ID, ENDPOINT, List.of(CREATED), TENANT, false, null, Instant.now());

        assertThat(subscription.accepts(CREATED)).isFalse();
    }

    @Test
    void shouldNotReflectLaterSourceChangesWhenConstructed() {

        final List<String> types = new ArrayList<>(List.of(CREATED));
        final WebhookSubscription subscription = WebhookSubscription.of(SUBSCRIPTION_ID, ENDPOINT, types, TENANT);

        types.add(DELETED);

        assertThat(subscription.accepts(DELETED)).isFalse();
    }

    @Test
    void shouldRejectTheSubscriptionWhenTheIdIsBlank() {

        assertThatThrownBy(() -> WebhookSubscription.of("  ", ENDPOINT, List.of(), null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("id");
    }
}
