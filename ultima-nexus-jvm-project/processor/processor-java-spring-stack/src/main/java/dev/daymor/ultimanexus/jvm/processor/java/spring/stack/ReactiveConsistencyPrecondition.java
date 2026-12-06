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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Validates that an entity's reactive and blocking adapters are
 * consistent, so a reactive stack never hands a blocking call to the
 * event loop.
 *
 * <p>
 * A reactive input adapter ({@code @ExposeReactiveRest} or
 * {@code @ExposeReactiveMessaging}) runs on a non-blocking event loop and
 * must therefore be backed by reactive output adapters. Pairing it with a
 * blocking output ({@code @PersistJpa}, {@code @PersistJooq},
 * {@code @CallHttp}, or {@code @ExposeMessaging}) would block the event
 * loop, so it is rejected with an error. The reverse — a reactive output
 * under a blocking input — works (the blocking thread waits on the
 * reactive result) but gains nothing, so it is reported as a warning that
 * suggests the matching reactive transport.
 * </p>
 *
 * <p>
 * Both directions of {@code @ExposeReactiveMessaging} are supported: the
 * inbound direction generates a reactive message-driven write surface over
 * the entity's reactive ports, and the outbound direction generates a
 * database-free reactive producer that fulfils the reactive write ports by
 * publishing events.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = ReactiveConsistencyPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ReactiveConsistencyPrecondition {

    /** Diagnostic-message prefix naming the offending entity. */
    private static final String ENTITY_PREFIX = "Entity ";

    private ReactiveConsistencyPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that the entity's reactive and blocking adapters do not
     * conflict.
     *
     * <p>
     * A reactive input over a blocking output is an error and returns
     * {@code false}; a reactive output under a blocking input is advisory —
     * reported as a note, returning {@code true} — because the pairing is
     * valid, merely wasteful. An entity with no reactive adapter, or a
     * consistently reactive one, is inert and returns {@code true}.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code false} only when a reactive input is paired
     *                     with a blocking output; {@code true} otherwise.
     */
    // PMD reads the compiler-diagnostic error(..)/note(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    public static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final AdapterPlan plan = metadata.adapterPlan();

        final boolean reactiveInput = plan.hasReactiveRestInput() || plan.hasReactiveMessagingInput();

        if (reactiveInput && plan.hasBlockingOutput()) {

            environment.error(blockingOutputMessage(metadata), origin);
            return false;
        }

        final boolean reactiveOutput
            = plan.hasR2dbcOutput() || plan.hasReactiveHttpOutput() || plan.hasReactiveMessagingOutput();

        // gRPC follows whichever stack it is paired with rather than being blocking or reactive in
        // itself: over a reactive output its procedures hand the service's publisher to the pump
        // instead of reading a value, so the reactivity is not wasted and the advice does not apply.
        if (reactiveOutput && !reactiveInput && !plan.hasGrpcInput() && plan.hasAnyInput()) {

            environment.note(blockingInputMessage(metadata), origin);
        }
        return true;
    }

    private static String blockingOutputMessage(final EntityMetadata metadata) {

        return ENTITY_PREFIX
            + metadata.entitySimpleName()
            + " exposes a reactive input but a blocking output, which would block the event loop. Pair the reactive "
            + "input with a reactive output (@PersistR2dbc, @CallHttpReactive, or @ExposeReactiveMessaging) instead of "
            + "the blocking @PersistJpa / @PersistJooq / @CallHttp / @ExposeMessaging.";
    }

    private static String blockingInputMessage(final EntityMetadata metadata) {

        return ENTITY_PREFIX
            + metadata.entitySimpleName()
            + " has a reactive output but only a blocking input, so the reactivity gains little. Add a reactive input "
            + "(@ExposeReactiveRest or @ExposeReactiveMessaging) for an end-to-end non-blocking stack.";
    }
}
