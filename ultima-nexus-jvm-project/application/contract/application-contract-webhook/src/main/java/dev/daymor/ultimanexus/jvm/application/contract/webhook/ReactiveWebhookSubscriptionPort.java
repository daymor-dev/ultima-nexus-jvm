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
import java.util.List;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

/**
 * The reactive peer of the subscription registry.
 *
 * <p>
 * A reactive application registers, lists and revokes endpoints through the
 * same registry as a blocking one; only the return shape differs, so the
 * two stay behaviourally identical. Every operation is scoped to a tenant
 * for the same isolation reason as the blocking port.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<WebhookSubscription> subscriptions = subscriptionPort.findAll("acme");
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSubscriptionPort
 * @since  0.9.0
 */
public interface ReactiveWebhookSubscriptionPort {

    /**
     * Registers a new endpoint and mints its signing secret.
     *
     * @param  endpoint    the absolute URL to deliver to.
     * @param  eventTypes  the wanted event types; empty means every type.
     * @param  tenant      the owning tenant, or {@code null}.
     * @param  description a consumer-supplied label, or {@code null}.
     * @return             the stored subscription and its one-time secret.
     */
    Flow.Publisher<WebhookRegistration>
        register(URI endpoint, List<String> eventTypes, @Nullable String tenant, @Nullable String description);

    /**
     * Returns the tenant's subscriptions.
     *
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the subscriptions.
     */
    Flow.Publisher<WebhookSubscription> findAll(@Nullable String tenant);

    /**
     * Returns one subscription owned by the tenant.
     *
     * @param  id     the subscription identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the subscription, empty when absent or foreign.
     */
    Flow.Publisher<WebhookSubscription> find(String id, @Nullable String tenant);

    /**
     * Returns the subscriptions an event should be delivered to.
     *
     * @param  eventType the event type being published.
     * @param  tenant    the tenant the event was raised in, or {@code null}.
     * @return           the matching active subscriptions.
     */
    Flow.Publisher<WebhookSubscription> findMatching(String eventType, @Nullable String tenant);

    /**
     * Returns the signing secret for a subscription.
     *
     * @param  id the subscription identifier.
     * @return    the secret, empty when the subscription is unknown.
     */
    Flow.Publisher<String> secretOf(String id);

    /**
     * Replaces a subscription's signing secret with a fresh one.
     *
     * @param  id     the subscription identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the new secret, empty when absent or foreign.
     */
    Flow.Publisher<String> rotateSecret(String id, @Nullable String tenant);

    /**
     * Removes a subscription, ending its deliveries.
     *
     * @param  id     the subscription identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        {@code true} when a subscription was removed.
     */
    Flow.Publisher<Boolean> delete(String id, @Nullable String tenant);
}
