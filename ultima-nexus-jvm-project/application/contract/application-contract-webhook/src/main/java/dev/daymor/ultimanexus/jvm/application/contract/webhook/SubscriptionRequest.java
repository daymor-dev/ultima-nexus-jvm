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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * What an external consumer sends to register a webhook endpoint.
 *
 * <p>
 * The consumer supplies only the URL, the event types they want, and an
 * optional label. They deliberately cannot choose the subscription's
 * identifier or its signing secret: both are minted by the application, so a
 * consumer can neither collide with another's subscription nor pick a
 * predictable secret that would make their deliveries forgeable.
 * </p>
 *
 * {@snippet :
 *
 * SubscriptionRequest request = new SubscriptionRequest(URI.create("https://consumer.example.com/hooks"),
 *     List.of("Order.CREATED"), "Order feed");
 * }
 *
 * @param  endpoint    the absolute URL deliveries should be POSTed to.
 * @param  eventTypes  the wanted event types; empty means every offered type.
 * @param  description a consumer-supplied label, or {@code null}.
 * @author             Malcolm Rozé
 * @see                WebhookSubscriptionPort
 * @since              0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "The event types are defensively copied via List.copyOf in the canonical constructor, so the "
        + "generated accessor returns a JDK-immutable list; SpotBugs cannot prove this through the @Nullable "
        + "component")
public record SubscriptionRequest(
    @Nullable URI endpoint, @Nullable List<String> eventTypes, @Nullable String description) {

    /**
     * Canonical constructor copying the requested types defensively.
     *
     * @param endpoint    the delivery URL.
     * @param eventTypes  the wanted event types.
     * @param description a consumer-supplied label, or {@code null}.
     */
    public SubscriptionRequest {

        if (eventTypes != null) {

            // A fresh immutable copy rather than a view: an unmodifiable wrapper still reflects later changes to
            // the caller's own list, so the accepted request could change after it was validated.
            eventTypes = List.copyOf(eventTypes);
        }
    }

    /**
     * Returns the requested endpoint, rejecting a request that omits it.
     *
     * <p>
     * The endpoint is validated here rather than by the transport so that
     * every entry point — REST, the typed client, a frontend form — refuses
     * the same incomplete request in the same way.
     * </p>
     *
     * @return                          the delivery URL.
     * @throws IllegalArgumentException when no endpoint was supplied.
     */
    public URI requiredEndpoint() {

        if (endpoint == null) {

            throw new IllegalArgumentException("endpoint is required to register a webhook subscription");
        }
        return endpoint;
    }

    /**
     * Returns the wanted event types, defaulting to every offered type.
     *
     * @return the requested event types, never {@code null}.
     */
    public List<String> resolvedEventTypes() {

        final List<String> requested = eventTypes;

        if (requested == null) {

            return List.of();
        }
        return requested;
    }
}
