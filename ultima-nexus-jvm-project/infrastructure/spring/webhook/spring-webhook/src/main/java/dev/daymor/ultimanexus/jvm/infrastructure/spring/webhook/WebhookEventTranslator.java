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

import java.util.Objects;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityTypeNames;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.EntityRef;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;

/**
 * Turns a domain event into the webhook event its subscribers receive.
 *
 * <p>
 * Shared by the blocking and the non-blocking event bridges, so a consumer
 * receives the same event type, entity reference and body whichever stack
 * the application runs on. Only the way the result is recorded differs
 * between the two.
 * </p>
 *
 * <p>
 * The entity type is the name the annotation was declared on, not the class
 * the event happens to carry: a stack may publish the generated persistence
 * entity ({@code OrderEntity}) or domain model ({@code OrderModel}), and a
 * consumer subscribes to {@code Order} either way — see
 * {@link EntityTypeNames}.
 * </p>
 *
 * {@snippet :
 *
 * WebhookEventTranslator translator
 *     = new WebhookEventTranslator(new WebhookSubscribableTypes(Set.of("Order")), credentials, payloads);
 * translator.translate(entityEvent).ifPresent(pipeline::fanOut);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookEventBridge
 * @since  0.9.0
 */
public class WebhookEventTranslator {

    /** The separator between the entity type and the operation. */
    private static final String TYPE_SEPARATOR = ".";

    /** The entity types declared subscribable. */
    private final WebhookSubscribableTypes subscribableTypes;

    /** Mints the identifier each event is deduplicated on. */
    private final WebhookCredentialFactory credentials;

    /** Renders the entity into the body a consumer receives. */
    private final WebhookPayloadWriter payloads;

    /**
     * Creates a translator offering only the given entity types.
     *
     * @param subscribableTypes the entity types offered as webhooks.
     * @param credentials       mints event identifiers.
     * @param payloads          renders the delivered body.
     */
    public WebhookEventTranslator(
        final WebhookSubscribableTypes subscribableTypes, final WebhookCredentialFactory credentials,
        final WebhookPayloadWriter payloads) {

        this.subscribableTypes = Objects.requireNonNull(subscribableTypes, "subscribableTypes");
        this.credentials = Objects.requireNonNull(credentials, "credentials");
        this.payloads = Objects.requireNonNull(payloads, "payloads");
    }

    /**
     * Returns the webhook event to offer for the given domain event.
     *
     * {@snippet :
     *
     * Optional<WebhookEvent> offered = translator.translate(new OrderCreatedEvent(order));
     * }
     *
     * @param  event the domain event just published.
     * @return       the webhook event, or empty when the entity is not
     *               offered as webhooks.
     */
    public Optional<WebhookEvent> translate(final EntityEvent<?> event) {

        final Object entity = event.entity();

        if (entity == null) {

            return Optional.empty();
        }
        final String entityType = EntityTypeNames.declaredNameOf(entity.getClass());

        if (!subscribableTypes.contains(entityType)) {

            return Optional.empty();
        }
        return Optional.of(WebhookEvent.of(credentials.newEventId(), entityType + TYPE_SEPARATOR + event.type().name(),
            EntityRef.of(entityType, payloads.identifierOf(entity)), payloads.render(entity)));
    }
}
