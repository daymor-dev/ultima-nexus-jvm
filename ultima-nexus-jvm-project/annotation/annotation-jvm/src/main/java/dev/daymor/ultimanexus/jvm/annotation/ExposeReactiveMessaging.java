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
 * Drives or fulfils an entity's use cases over a reactive messaging
 * transport.
 *
 * <p>
 * {@code @ExposeReactiveMessaging} is the peer of {@code @ExposeMessaging}
 * for the reactive stack: where {@code @ExposeMessaging} binds the use
 * cases to per-message handler functions, this binds them to reactive
 * stream functions over {@code Flux}, processing an incoming stream of
 * messages non-blockingly and emitting outbound events as a reactive
 * stream. An entity can therefore be a fully non-blocking
 * {@code messaging-in -> service -> messaging-out} processor with no
 * database.
 * </p>
 *
 * <p>
 * Use it within a reactive stack so the stream is never handed a blocking
 * call; a reactive binding combined with a blocking output is reported.
 * </p>
 *
 * {@snippet :
 * // Reactive outbound messaging instead of persistence
 * @GenerateStack
 * @ExposeReactiveRest
 * @ExposeReactiveMessaging(destination = "quote", direction = "OUTBOUND")
 * public record Quote(@Nullable UUID id, BigDecimal price) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @see    ExposeReactiveRest
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ExposeReactiveMessaging {

    /**
     * The destination the reactive messaging adapter binds to — a topic,
     * queue, or exchange name depending on the active broker.
     *
     * <p>
     * When empty (the default), the destination is auto-derived from the
     * entity name.
     * </p>
     *
     * @return the destination name, or empty for auto-derivation
     */
    String destination() default "";

    /**
     * Which direction(s) the reactive messaging adapter carries.
     *
     * <p>
     * {@code "INBOUND"} (the default) drives the use cases from an
     * incoming reactive stream while persistence stays the default
     * output; {@code "OUTBOUND"} fulfils the output ports by emitting a
     * reactive stream of messages instead of persisting, replacing the
     * default; {@code "BOTH"} does both, yielding a database-free
     * non-blocking {@code messaging-in -> service -> messaging-out}
     * processor.
     * </p>
     *
     * @return the direction name
     */
    String direction() default "INBOUND";

    /**
     * Which lifecycle operations the reactive messaging adapter carries.
     *
     * <p>
     * {@code "SAVE"}, {@code "UPDATE_BY_ID"}, {@code "DELETE_BY_ID"}, and
     * the other {@link CrudOperation} names. Empty (the default) carries
     * every operation enabled on the core.
     * </p>
     *
     * @return the operation names, or empty for all
     */
    String[] operations() default {};

    /**
     * How a body-driven bulk operation behaves when driven by an inbound
     * reactive stream.
     *
     * <p>
     * {@link BulkDeliverySemantic#ATOMIC} (the default) runs each batch
     * all-or-nothing and fails the batch's {@code Mono} when an item fails,
     * which the generated function logs at error level before it consumes
     * the next message (a reactive function takes no part in the binder's
     * dead-letter handling); {@link BulkDeliverySemantic#BEST_EFFORT}
     * commits the successful items and logs the failures;
     * {@link BulkDeliverySemantic#NONE} withholds the bulk variants over
     * messaging while keeping the per-item commands. A bulk command is
     * generated only when the entity enables the bulk operation and keeps
     * a database output — a bulk write must persist.
     * </p>
     *
     * @return the bulk delivery semantic
     */
    BulkDeliverySemantic bulkDelivery() default BulkDeliverySemantic.ATOMIC;
}
