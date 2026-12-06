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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Offers an entity's changes to external systems as managed webhooks.
 *
 * <p>
 * Annotating an entity turns its domain events into a product surface:
 * consumers register their own URLs against a generated subscription
 * registry, and every matching change is then delivered to them as a signed
 * HTTP POST, retried on failure and dead-lettered when an endpoint stays
 * broken. This is the subscribe-and-receive shape an external integrator
 * expects, rather than a single outbound call the application decides to
 * make.
 * </p>
 *
 * <p>
 * Deliveries are signed per the Standard Webhooks specification, so a
 * consumer verifies them with an off-the-shelf library. Each subscription
 * carries its own secret, which means one consumer's leaked secret cannot be
 * used to forge deliveries to another.
 * </p>
 *
 * <p>
 * The entity must also publish domain events, since those are what there is
 * to deliver. Annotating an entity that publishes none is reported as an
 * error at compile time rather than producing a registry no event ever
 * reaches.
 * </p>
 *
 * {@snippet :
 *
 * @GenerateStack
 * @Events(publish = {
 *     "CREATED", "UPDATED"
 * })
 * @WebhookSubscribable(eventTypes = {
 *     "Order.CREATED", "Order.UPDATED"
 * })
 * public record Order(@Id UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Events
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface WebhookSubscribable {

    /**
     * The event types consumers may subscribe to.
     *
     * <p>
     * Naming them explicitly makes the offered surface a deliberate choice
     * rather than whatever the entity happens to publish, so adding an
     * internal event does not silently widen what external systems receive.
     * Left empty, every event the entity publishes is offered.
     * </p>
     *
     * @return the offered event types.
     */
    String[] eventTypes() default {};

    /**
     * The base path the subscription registry is exposed at.
     *
     * <p>
     * Left empty, the registry is served under the entity's own path, which
     * keeps a consumer's subscription endpoints beside the resource they
     * concern. That path is derived exactly as the entity's REST path is:
     * kebab-case and plural, so {@code TrackProcessing} is served at
     * {@code /track-processings}, and a path declared on the entity's
     * {@code @GenerateStack} is honoured.
     * </p>
     *
     * @return the registry path.
     */
    String path() default "";

    /**
     * Whether consumers may register endpoints over the API.
     *
     * <p>
     * Turning this off keeps the delivery pipeline while making the registry
     * read-only, for applications that provision subscriptions themselves
     * rather than letting consumers self-serve.
     * </p>
     *
     * @return whether self-service registration is offered.
     */
    boolean selfService() default true;
}
