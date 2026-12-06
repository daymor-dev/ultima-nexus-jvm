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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.Set;
import java.util.concurrent.Flow;
import java.util.function.Function;
import java.util.function.Supplier;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.writable.ReplaceIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WritableFields;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Sets the values the server owns on a model before a reactive create or full
 * replacement reaches its output port.
 *
 * <p>
 * The reactive peer of the blocking write preparation. The defaults hand the
 * model back unchanged; a generated service overrides them for an entity with
 * server-managed state — a {@code @StateMachine} entity starts every new row in
 * its initial state, and keeps the stored state on a replacement, so the state
 * changes only through its transitions whatever the request body carried. A
 * replacement reads the stored row, so its hook returns a publisher; the write
 * is subscribed only once that publisher yields the prepared model, inside the
 * write's transaction and before its guards.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public Flow.Publisher<Shipment> prepareUpdate(final UUID id, final Shipment model) {
 *
 *     return ReactorFlow.toFlow(ReactorFlow.toFlux(outputPort.findById(id))
 *         .next()
 *         .map(stored -> model.toBuilder().status(stored.getStatus()).build())
 *         .defaultIfEmpty(model));
 * }
 * }
 *
 * @param  <I> the identifier type of the written entity.
 * @param  <M> the model type the service writes.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceWriteGuarded
 * @since      0.9.0
 */
public interface ReactiveServiceWritePreparation<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Returns the model a create stores.
     *
     * @param  model the model the caller asked to create.
     * @return       the model with its server-managed values set; the
     *               argument itself by default.
     */
    default M prepareCreate(final M model) {

        return model;
    }

    /**
     * Returns the model a full replacement stores.
     *
     * @param  id    the identifier of the replaced row.
     * @param  model the replacement the caller sent.
     * @return       a publisher of the replacement with its server-managed
     *               values carried over from the stored row; of the argument
     *               itself by default.
     */
    default Flow.Publisher<M> prepareUpdate(final I id, final M model) {

        return ReactorFlow.toFlow(Mono.just(model));
    }

    /**
     * Returns the write, subscribed with the prepared replacement once
     * {@link #prepareUpdate(Comparable, Identifiable)} yields it.
     *
     * <p>
     * The addressed identifier is authoritative ({@link ReplaceIdentity}): a replacement that omits its id is written
     * over the addressed row, and one that carries another id fails with an {@code InvalidInputException} before it is
     * prepared.
     * </p>
     *
     * @param  <R>   the write's element type.
     * @param  id    the identifier of the replaced row.
     * @param  model the replacement the caller sent.
     * @param  write builds the write from the prepared replacement.
     * @return       the write over the prepared replacement.
     */
    default <
        R> Flow.Publisher<R> withPreparedUpdate(final I id, final M model, final Function<M, Flow.Publisher<R>> write) {

        return ReactorFlow.toFlow(
            Mono.<Void>fromRunnable(() -> ReplaceIdentity.require(id, model.getId(), model.getClass().getSimpleName()))
                .then(ReactorFlow.toMono(prepareUpdate(id, model)))
                .flatMapMany(prepared -> ReactorFlow.toFlux(write.apply(prepared))));
    }

    /**
     * Returns the properties only the server writes.
     *
     * <p>
     * A write that names fields — {@code updateFieldsByIdIf} — never reaches
     * {@link #prepareUpdate}, which carries server-managed values over a whole
     * replacement. What it must do instead is refuse to write those values
     * itself, so a {@code @StateMachine} entity names its state property here
     * and the state still moves only through its transitions.
     * </p>
     *
     * @return the property names a write by field name must refuse; none by
     *         default.
     */
    default Set<String> serverOwnedFields() {

        return Set.of();
    }

    /**
     * Returns the write over a field selection, or a publisher failing when the
     * selection is empty or names a property only the server writes.
     *
     * @param  <R>    the write's element type.
     * @param  fields the property names the write asked to change.
     * @param  write  supplies the write; invoked only for an acceptable selection.
     * @return        the write, or a publisher failing with the refusal.
     */
    default <
        R> Flow.Publisher<R> withWritableFields(final Set<String> fields, final Supplier<Flow.Publisher<R>> write) {

        return ReactorFlow.toFlow(Mono.<Void>fromRunnable(() -> WritableFields.require(fields, serverOwnedFields()))
            .thenMany(Flux.defer(() -> ReactorFlow.toFlux(write.get()))));
    }
}
