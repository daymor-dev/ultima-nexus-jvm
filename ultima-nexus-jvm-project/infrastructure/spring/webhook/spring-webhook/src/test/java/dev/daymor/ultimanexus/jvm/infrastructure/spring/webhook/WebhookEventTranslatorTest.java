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

import java.io.Serial;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebhookEventTranslator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookEventTranslatorTest {

    /** The entity type offered as managed webhooks. */
    private static final String SUBSCRIBABLE_TYPE = "Order";

    /** The translator under test, offering only {@link #SUBSCRIBABLE_TYPE}. */
    private final WebhookEventTranslator translator
        = new WebhookEventTranslator(new WebhookSubscribableTypes(Set.of(SUBSCRIBABLE_TYPE)),
            new WebhookCredentialFactory(), new WebhookPayloadWriter(new ObjectMapper()));

    @Test
    void shouldOfferNothingWhenTheEntityIsNotSubscribable() {

        // Adding an internal event must never silently widen what external systems receive.
        assertThat(translator.translate(new TestEvent(new AuditEntry(UUID.randomUUID()), EventType.CREATED))).isEmpty();
    }

    @Test
    void shouldNameTheEventTypeFromTheEntityAndOperationWhenOffering() {

        final WebhookEvent offered = translate(new Order(UUID.randomUUID()), EventType.UPDATED);

        assertThat(offered.type()).isEqualTo("Order.UPDATED");
    }

    @Test
    void shouldNameTheDeclaredTypeWhenTheEventCarriesTheGeneratedEntity() {

        final WebhookEvent offered = translate(new OrderEntity(UUID.randomUUID()), EventType.CREATED);

        // A reactive stack publishes the generated persistence entity; the consumer subscribed to "Order".
        assertThat(offered.entityType()).isEqualTo(SUBSCRIBABLE_TYPE);
    }

    @Test
    void shouldCarryTheEntityIdentifierWhenOffering() {

        final UUID id = UUID.randomUUID();

        final WebhookEvent offered = translate(new Order(id), EventType.CREATED);

        assertThat(offered.entityId()).isEqualTo(id.toString());
    }

    @Test
    void shouldRenderTheEntityAsTheDeliveredBodyWhenOffering() {

        final WebhookEvent offered = translate(new Order(UUID.randomUUID()), EventType.CREATED);

        // The body is what the signature covers, so a consumer must receive the entity's own JSON.
        assertThat(offered.payload()).contains("id");
    }

    @Test
    void shouldGiveEachOccurrenceItsOwnIdentifierWhenOffering() {

        final WebhookEvent first = translate(new Order(UUID.randomUUID()), EventType.CREATED);
        final WebhookEvent second = translate(new Order(UUID.randomUUID()), EventType.CREATED);

        // Consumers deduplicate on the event id, so two distinct occurrences must not share one.
        assertThat(first.id()).isNotEqualTo(second.id());
    }

    private WebhookEvent translate(final Object entity, final EventType type) {

        return translator.translate(new TestEvent(entity, type)).orElseThrow();
    }

    /**
     * The event the translator is handed.
     *
     * @param  entity the changed entity.
     * @param  type   the operation that changed it.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    private record TestEvent(Object entity, EventType type) implements EntityEvent<Object> {

        // The translator reads only the entity and the operation, so nothing more is modelled here.
    }

    /**
     * A subscribable entity, as the blocking stack publishes it.
     *
     * @param  id the entity identifier.
     * @author    Malcolm Rozé
     * @since     0.9.0
     */
    private record Order(UUID id) implements Identifiable<UUID> {

        /** Serialization version. */
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return 0;
        }
    }

    /**
     * The same subscribable entity, as the generated persistence entity a
     * reactive stack publishes.
     *
     * @param  id the entity identifier.
     * @author    Malcolm Rozé
     * @since     0.9.0
     */
    private record OrderEntity(UUID id) implements Identifiable<UUID> {

        /** Serialization version. */
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return 0;
        }
    }

    /**
     * An entity that is not offered as webhooks.
     *
     * @param  id the entity identifier.
     * @author    Malcolm Rozé
     * @since     0.9.0
     */
    private record AuditEntry(UUID id) implements Identifiable<UUID> {

        /** Serialization version. */
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return 0;
        }
    }
}
