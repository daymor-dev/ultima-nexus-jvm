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

import java.util.Objects;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookEventTranslator;

/**
 * Offers the application's domain events to its webhook subscribers without
 * blocking.
 *
 * <p>
 * The non-blocking peer of the blocking event bridge, sharing its
 * {@link WebhookEventTranslator}: a consumer receives the same event type,
 * entity reference and body whichever stack the application runs on.
 * </p>
 *
 * <p>
 * It records after the change commits. A reactive transaction is carried in
 * the subscriber context rather than on a thread, so a listener cannot join
 * it; recording afterwards is what keeps a change that rolls back from ever
 * being announced to a subscriber. Spring subscribes to the returned
 * {@link Mono} as part of the commit, so the fan-out runs on the event loop
 * without holding a thread per subscriber. An event published outside any
 * transaction is recorded straight away.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveWebhookEventBridge bridge = new ReactiveWebhookEventBridge(pipeline, translator);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveWebhookDeliveryPipeline
 * @since  0.9.0
 */
public class ReactiveWebhookEventBridge {

    /** Records what each event is owed to. */
    private final ReactiveWebhookDeliveryPipeline pipeline;

    /** Turns a domain event into the webhook event subscribers receive. */
    private final WebhookEventTranslator translator;

    /**
     * Creates a bridge over the reactive delivery pipeline.
     *
     * @param pipeline   records what each event is owed to.
     * @param translator turns a domain event into a webhook event.
     */
    public ReactiveWebhookEventBridge(
        final ReactiveWebhookDeliveryPipeline pipeline, final WebhookEventTranslator translator) {

        this.pipeline = Objects.requireNonNull(pipeline, "pipeline");
        this.translator = Objects.requireNonNull(translator, "translator");
    }

    /**
     * Records the committed event as owed to every subscriber that wants it.
     *
     * {@snippet :
     *
     * Mono<Void> recorded = bridge.onEntityEvent(new OrderCreatedEvent(order));
     * }
     *
     * @param  event the domain event just committed.
     * @return       a {@link Mono} completing once the deliveries are
     *               recorded, or completing empty when the entity is not
     *               offered as webhooks.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public Mono<Void> onEntityEvent(final EntityEvent<?> event) {

        return Mono.justOrEmpty(translator.translate(event))
            .flatMap(offered -> ReactorFlow.toMono(pipeline.fanOut(offered)))
            .then();
    }
}
