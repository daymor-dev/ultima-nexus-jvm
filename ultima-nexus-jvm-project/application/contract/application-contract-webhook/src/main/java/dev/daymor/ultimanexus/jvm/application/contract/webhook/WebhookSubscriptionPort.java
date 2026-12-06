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
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * The registry of endpoints external consumers have subscribed with.
 *
 * <p>
 * Every read is scoped to a tenant. That is not a convenience filter but the
 * isolation boundary itself: a consumer must not be able to see, modify, or
 * receive events for another tenant's endpoints, so the tenant is a
 * parameter of each operation rather than something a caller may forget to
 * apply.
 * </p>
 *
 * <p>
 * Registration returns the signing secret exactly once, because the stored
 * form is not meant to be readable afterwards. A consumer that loses its
 * secret rotates it rather than retrieving it.
 * </p>
 *
 * {@snippet :
 *
 * WebhookRegistration registration = subscriptionPort.register(URI.create("https://consumer.example.com/hooks"),
 *     List.of("Order.CREATED"), "acme", "Order feed");
 *
 * String secret = registration.secret(); // shown to the consumer once
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSubscription
 * @since  0.9.0
 */
public interface WebhookSubscriptionPort {

    /**
     * Registers a new endpoint and mints its signing secret.
     *
     * @param  endpoint    the absolute URL to deliver to.
     * @param  eventTypes  the wanted event types; empty means every type.
     * @param  tenant      the owning tenant, or {@code null} when the
     *                     application is single-tenant.
     * @param  description a consumer-supplied label, or {@code null}.
     * @return             the stored subscription and its one-time secret.
     */
    WebhookRegistration
        register(URI endpoint, List<String> eventTypes, @Nullable String tenant, @Nullable String description);

    /**
     * Returns the tenant's subscriptions.
     *
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the subscriptions, never {@code null}.
     */
    List<WebhookSubscription> findAll(@Nullable String tenant);

    /**
     * Returns one subscription owned by the tenant.
     *
     * @param  id     the subscription identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the subscription, or empty when it does not exist or
     *                belongs to another tenant.
     */
    Optional<WebhookSubscription> find(String id, @Nullable String tenant);

    /**
     * Returns the subscriptions an event should be delivered to.
     *
     * @param  eventType the event type being published.
     * @param  tenant    the tenant the event was raised in, or {@code null}.
     * @return           the matching active subscriptions.
     */
    List<WebhookSubscription> findMatching(String eventType, @Nullable String tenant);

    /**
     * Returns the signing secret for a subscription.
     *
     * <p>
     * This is the delivery pipeline's read, not a consumer-facing one: it
     * exists so an attempt can be signed, and is never exposed over the
     * registry's own transport.
     * </p>
     *
     * @param  id the subscription identifier.
     * @return    the secret, or empty when the subscription is unknown.
     */
    Optional<String> secretOf(String id);

    /**
     * Replaces a subscription's signing secret with a fresh one.
     *
     * @param  id     the subscription identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the new secret, or empty when the subscription does not
     *                exist or belongs to another tenant.
     */
    Optional<String> rotateSecret(String id, @Nullable String tenant);

    /**
     * Removes a subscription, ending its deliveries.
     *
     * @param  id     the subscription identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        {@code true} when a subscription was removed.
     */
    boolean delete(String id, @Nullable String tenant);
}
