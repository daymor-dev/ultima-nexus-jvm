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
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link WebhookEventBridge}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class WebhookEventBridgeTest {

    /** The entity type offered as managed webhooks. */
    private static final String SUBSCRIBABLE_TYPE = "Order";

    /** Records what each event is owed to. */
    @Mock
    private WebhookDeliveryPipeline pipeline;

    /** Captures the event offered to the pipeline. */
    @Captor
    private ArgumentCaptor<WebhookEvent> offered;

    @Test
    void shouldOfferTheEventWhenItsEntityIsSubscribable() {

        bridge().onEntityEvent(new TestEvent(new Order(UUID.randomUUID()), EventType.CREATED));

        then(pipeline).should().fanOut(offered.capture());
        assertThat(offered.getValue().entityType()).isEqualTo(SUBSCRIBABLE_TYPE);
    }

    @Test
    void shouldLeaveThePipelineUntouchedWhenTheEntityIsNotSubscribable() {

        bridge().onEntityEvent(new TestEvent(new AuditEntry(UUID.randomUUID()), EventType.CREATED));

        then(pipeline).shouldHaveNoInteractions();
    }

    private WebhookEventBridge bridge() {

        return new WebhookEventBridge(pipeline,
            new WebhookEventTranslator(new WebhookSubscribableTypes(Set.of(SUBSCRIBABLE_TYPE)),
                new WebhookCredentialFactory(), new WebhookPayloadWriter(new ObjectMapper())));
    }

    /**
     * The event the bridge is handed.
     *
     * @param  entity the changed entity.
     * @param  type   the operation that changed it.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    private record TestEvent(Object entity, EventType type) implements EntityEvent<Object> {

        // The bridge reads only the entity and the operation, so nothing more is modelled here.
    }

    /**
     * A subscribable entity.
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
