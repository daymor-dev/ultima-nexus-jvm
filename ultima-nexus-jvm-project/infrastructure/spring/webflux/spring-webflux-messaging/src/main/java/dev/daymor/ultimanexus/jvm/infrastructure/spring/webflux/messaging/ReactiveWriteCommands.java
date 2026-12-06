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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import java.io.Serializable;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.BiFunction;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The write commands a {@link ReactiveMessageCommandDispatcher} runs, with the port calls already bound: against
 * the plain ports, or against the scope-taking ports of an owned entity in a fixed {@link OwnershipScope}.
 *
 * <p>
 * An absent command is an empty {@link Optional}, which is how a binding that carries only some of the write
 * operations disables the others.
 * </p>
 *
 * @param  <I>     the entity identifier type.
 * @param  <M>     the entity model type.
 * @param  save    the save command, empty when not carried.
 * @param  update  the update command, empty when not carried.
 * @param  delete  the delete command, empty when not carried.
 * @param  restore the restore command, empty when not carried.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
record ReactiveWriteCommands<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>(
    Optional<Function<M, Flow.Publisher<?>>> save, Optional<BiFunction<I, M, Flow.Publisher<?>>> update,
    Optional<Function<I, Flow.Publisher<?>>> delete, Optional<Function<I, Flow.Publisher<?>>> restore) {

    /**
     * Binds the commands to the plain ports.
     *
     * @param  ports the plain write ports, never {@code null}.
     * @param  <I>   the entity identifier type.
     * @param  <M>   the entity model type.
     * @return       the commands.
     */
    static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> ReactiveWriteCommands<I, M>
        unscoped(final ReactiveWritePorts<I, M> ports) {

        return new ReactiveWriteCommands<>(Optional.ofNullable(ports.save()).map(port -> port::save),
            Optional.ofNullable(ports.update()).map(port -> port::updateById),
            Optional.ofNullable(ports.delete()).map(port -> port::deleteById),
            Optional.ofNullable(ports.restore()).map(port -> port::restoreById));
    }

    /**
     * Binds the commands to the scope-taking ports, acting in one scope.
     *
     * @param  ports the scope-taking write ports, never {@code null}.
     * @param  scope the scope every command acts in, never {@code null}.
     * @param  <I>   the entity identifier type.
     * @param  <M>   the entity model type.
     * @return       the commands.
     */
    static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> ReactiveWriteCommands<I, M>
        scoped(final ReactiveOwnedWritePorts<I, M> ports, final OwnershipScope scope) {

        return new ReactiveWriteCommands<>(
            Optional.ofNullable(ports.save()).map(port -> model -> port.save(scope, model)),
            Optional.ofNullable(ports.update()).map(port -> (id, model) -> port.updateById(scope, id, model)),
            Optional.ofNullable(ports.delete()).map(port -> id -> port.deleteById(scope, id)),
            Optional.ofNullable(ports.restore()).map(port -> id -> port.restoreById(scope, id)));
    }
}
