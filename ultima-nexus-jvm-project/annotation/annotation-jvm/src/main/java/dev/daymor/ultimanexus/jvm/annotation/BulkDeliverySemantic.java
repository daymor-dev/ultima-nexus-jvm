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

/**
 * How a body-driven bulk operation behaves when driven by an inbound
 * broker message rather than an HTTP request.
 *
 * <p>
 * A bulk operation ({@code saveAll} / {@code updateAll} /
 * {@code deleteAllById}) returns a per-item result that an HTTP response
 * carries as a {@code 207 Multi-Status}. A fire-and-forget message has no
 * response, so the per-item outcome cannot be returned to the caller —
 * the entity must declare what should happen when some items fail. This
 * choice is independent of the REST surface: the same entity can expose a
 * {@code 207} bulk endpoint over HTTP and an {@link #ATOMIC} bulk command
 * over messaging.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @ExposeMessaging(destination = "order", bulkDelivery = BulkDeliverySemantic.ATOMIC)
 * public record Order(@Nullable UUID id, String sku) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ExposeMessaging
 * @since  0.9.0
 */
public enum BulkDeliverySemantic {

    /**
     * The whole batch runs in a single all-or-nothing transaction. Any
     * item failing rolls back every item in the batch and the consumer
     * rethrows, so the broker routes the message to its dead-letter
     * queue for inspection or redelivery.
     *
     * <p>
     * This is the safe default: a partial commit cannot happen, and a
     * failure is never lost — it surfaces on the dead-letter queue rather
     * than vanishing silently. Suitable whenever every item must succeed
     * together or the batch must not apply at all.
     * </p>
     */
    ATOMIC,

    /**
     * Each item runs independently; the successful items commit and the
     * failed items are logged at {@code WARN}, and the consumer never
     * rethrows.
     *
     * <p>
     * Suitable for idempotent or failure-tolerant pipelines where a
     * single bad item should not block the rest and redelivery of the
     * whole batch would duplicate the already-applied items. Partial
     * failures are recorded in the application log, not on a dead-letter
     * queue.
     * </p>
     */
    BEST_EFFORT,

    /**
     * The bulk operations are not exposed over messaging for this entity.
     *
     * <p>
     * The per-item commands (save / update / delete) remain available;
     * only the body-driven bulk variants are withheld. Use this when an
     * entity's REST surface offers bulk but its messaging surface should
     * accept only single-item commands.
     * </p>
     */
    NONE
}
