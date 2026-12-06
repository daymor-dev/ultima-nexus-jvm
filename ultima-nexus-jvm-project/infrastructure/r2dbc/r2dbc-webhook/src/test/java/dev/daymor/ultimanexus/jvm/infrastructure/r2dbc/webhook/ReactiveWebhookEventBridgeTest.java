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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEvent;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookEventTranslator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookPayloadWriter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookSubscribableTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ReactiveWebhookEventBridge}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveWebhookEventBridgeTest {

    /** The entity type offered as managed webhooks. */
    private static final String SUBSCRIBABLE_TYPE = "Invoice";

    /** Records what each event is owed to. */
    @Mock
    private ReactiveWebhookDeliveryPipeline pipeline;

    /** Captures the event offered to the pipeline. */
    @Captor
    private ArgumentCaptor<WebhookEvent> offered;

    @Test
    void shouldRecordTheDeclaredTypeWhenTheCommittedEntityIsSubscribable() {

        given(pipeline.fanOut(any())).willReturn(JdkFlowAdapter.publisherToFlowPublisher(Mono.just(1L)));

        StepVerifier.create(bridge().onEntityEvent(new TestEvent(new InvoiceEntity("INV-1"), EventType.CREATED)))
            .verifyComplete();

        then(pipeline).should().fanOut(offered.capture());
        assertThat(offered.getValue().type()).isEqualTo("Invoice.CREATED");
    }

    @Test
    void shouldCompleteWithoutRecordingWhenTheEntityIsNotSubscribable() {

        StepVerifier.create(bridge().onEntityEvent(new TestEvent(new AuditEntry("AUD-1"), EventType.CREATED)))
            .verifyComplete();

        then(pipeline).shouldHaveNoInteractions();
    }

    private ReactiveWebhookEventBridge bridge() {

        return new ReactiveWebhookEventBridge(pipeline,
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
     * A subscribable entity, as the generated persistence entity the reactive
     * stack publishes.
     *
     * @param  reference the invoice's business reference.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    private record InvoiceEntity(String reference) {

        // Only the class name and the rendered body matter to the bridge.
    }

    /**
     * An entity that is not offered as webhooks.
     *
     * @param  reference the entry's reference.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    private record AuditEntry(String reference) {

        // Only the class name matters to the bridge.
    }
}
