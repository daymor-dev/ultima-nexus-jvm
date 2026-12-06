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

import org.springframework.context.event.EventListener;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;

/**
 * Offers the application's domain events to its webhook subscribers.
 *
 * <p>
 * The bridge listens to the events the application already publishes rather
 * than introducing a parallel path, so a managed webhook delivers exactly
 * what the rest of the system sees. It records on the thread that published
 * the event, so the delivery is owed as soon as the change is announced.
 * </p>
 *
 * <p>
 * Only entities that were declared subscribable are offered — see
 * {@link WebhookEventTranslator}. An event from any other entity passes
 * straight through, so adding an internal event never silently widens what
 * external systems receive.
 * </p>
 *
 * {@snippet :
 *
 * WebhookEventBridge bridge = new WebhookEventBridge(pipeline, translator);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDeliveryPipeline
 * @since  0.9.0
 */
public class WebhookEventBridge {

    /** Records what each event is owed to. */
    private final WebhookDeliveryPipeline pipeline;

    /** Turns a domain event into the webhook event subscribers receive. */
    private final WebhookEventTranslator translator;

    /**
     * Creates a bridge over the delivery pipeline.
     *
     * @param pipeline   records what each event is owed to.
     * @param translator turns a domain event into a webhook event.
     */
    public WebhookEventBridge(final WebhookDeliveryPipeline pipeline, final WebhookEventTranslator translator) {

        this.pipeline = Objects.requireNonNull(pipeline, "pipeline");
        this.translator = Objects.requireNonNull(translator, "translator");
    }

    /**
     * Records the event as owed to every subscriber that wants it.
     *
     * {@snippet :
     *
     * bridge.onEntityEvent(new OrderCreatedEvent(order));
     * }
     *
     * @param event the domain event just published.
     */
    @EventListener
    public void onEntityEvent(final EntityEvent<?> event) {

        translator.translate(event).ifPresent(pipeline::fanOut);
    }
}
