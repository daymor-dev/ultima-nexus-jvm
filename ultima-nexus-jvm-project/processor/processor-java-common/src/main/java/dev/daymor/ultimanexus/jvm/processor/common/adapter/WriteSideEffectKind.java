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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

/**
 * A driven side-effect that runs around an entity's persisted write when the
 * entity keeps a relational store for its business rules.
 *
 * <p>
 * A store-free output adapter (see {@link OutputAdapterKind}) <em>replaces</em>
 * the store: the write surface is the model call, the HTTP request, or the
 * published event, and nothing is persisted. A store-keeping side-effect is the
 * dual: the entity still persists through its relational store with the full
 * CRUD surface, and the side-effect runs woven into the service's write
 * overrides — in the same write transaction, around the persisted result. This
 * enum names the side-effect kinds the service weave can emit; the directive
 * details (the AI prompt, the HTTP service, the event types) are carried by
 * {@link AdapterPlan}.
 * </p>
 *
 * {@snippet :
 *
 * if (adapterPlan.hasStoreKeepingSideEffect()) {
 *
 *     // weave each declared WriteSideEffectKind into the service write overrides
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AdapterPlan#hasStoreKeepingSideEffect()
 * @see    OutputAdapterKind
 * @since  0.9.0
 */
public enum WriteSideEffectKind {

    /**
     * An AI model call that enriches the persisted entity, selected by
     * {@code @CallAi} alongside a relational store. After the entity persists,
     * the prompt is rendered from its fields, the model is called through the
     * neutral AI ports, and the result is written into the {@code into} field
     * and re-persisted within the same transaction.
     */
    AI_ENRICH,

    /**
     * An outbound HTTP call to a downstream service, selected by
     * {@code @CallHttp} alongside a relational store. After the entity persists,
     * the persisted model is sent to the service through the neutral
     * {@code HttpClientPort} — {@code POST} on save, {@code PUT} on update,
     * {@code DELETE} on delete — within the same transaction.
     */
    HTTP_CALL,

    /**
     * A domain-event publish, selected by
     * {@code @ExposeMessaging(direction = "OUTBOUND" | "BOTH")} alongside a
     * relational store. After the entity persists, the matching
     * {@code {Entity}<Change>Event} is published through the neutral
     * {@code EventPublisherPort} within the same transaction, so an
     * {@code AFTER_COMMIT} listener only observes committed changes.
     */
    MESSAGING_PUBLISH,

    /**
     * A notification send, selected by {@code @SendNotification} alongside a
     * relational store. Once the write commits, the declared channels are
     * each sent through the neutral {@code NotificationPort}, with the
     * recipient, subject and body rendered from the persisted model. The
     * send runs after commit rather than inside the transaction, so a
     * notification never fires for a write that rolled back — a message,
     * unlike a database row, cannot be taken back.
     */
    NOTIFICATION_SEND
}
