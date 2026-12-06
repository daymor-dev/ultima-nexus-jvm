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
 * Exposes an entity's use-case core over a messaging transport — as a
 * driving input adapter, a driven output adapter, or both.
 *
 * <p>
 * An <em>inbound</em> messaging adapter drives the use cases from an
 * incoming broker message, the peer of {@link ExposeRest}: a message
 * arrives and a write executes, with no REST controller required. An
 * <em>outbound</em> messaging adapter fulfils the core's output ports
 * by emitting to a broker rather than (or in addition to) persisting,
 * so a core can react and forward without a database. Combining the
 * two yields a {@code messaging-in -> service -> messaging-out}
 * processor.
 * </p>
 *
 * {@snippet :
 * // A message-driven entity with no REST surface
 * @GenerateStack
 * @ExposeMessaging(destination = "orders")
 * public record Order(@Nullable UUID id, String sku) {}
 * }
 *
 * <p>
 * The concrete broker and serialization are runtime concerns selected
 * by configuration, keeping the annotation transport-agnostic.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ExposeMessaging {

    /**
     * The destination the messaging adapter binds to — a topic,
     * queue, or exchange name depending on the active broker.
     *
     * <p>
     * When empty (the default), the destination is auto-derived from
     * the entity name.
     * </p>
     *
     * @return the destination name, or empty for auto-derivation
     */
    String destination() default "";

    /**
     * Which direction(s) the messaging adapter carries.
     *
     * <p>
     * {@code "INBOUND"} (the default) drives the use cases from incoming
     * messages while persistence stays the default JPA output;
     * {@code "OUTBOUND"} fulfils the output ports by emitting messages
     * instead of persisting, replacing the JPA default; {@code "BOTH"}
     * does both, yielding a database-free
     * {@code messaging-in -> service -> messaging-out} processor.
     * </p>
     *
     * @return the direction name
     */
    String direction() default "INBOUND";

    /**
     * Which lifecycle operations the messaging adapter carries.
     *
     * <p>
     * {@code "SAVE"}, {@code "UPDATE_BY_ID"}, {@code "DELETE_BY_ID"},
     * and the other {@link CrudOperation} names. Empty (the default)
     * carries every operation enabled on the core.
     * </p>
     *
     * @return the operation names, or empty for all
     */
    String[] operations() default {};

    /**
     * How a body-driven bulk operation behaves when driven by an inbound
     * message.
     *
     * <p>
     * {@link BulkDeliverySemantic#ATOMIC} (the default) runs each batch
     * all-or-nothing and routes a failed batch to the broker's
     * dead-letter queue; {@link BulkDeliverySemantic#BEST_EFFORT} commits
     * the successful items and logs the failures; {@link
     * BulkDeliverySemantic#NONE} withholds the bulk variants over
     * messaging while keeping the per-item commands. A bulk command is
     * generated only when the entity enables the bulk operation and keeps
     * a database output — a bulk write must persist.
     * </p>
     *
     * @return the bulk delivery semantic
     */
    BulkDeliverySemantic bulkDelivery() default BulkDeliverySemantic.ATOMIC;
}
