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

import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.writable.ReactiveWriteGuard;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Consults the entity's {@link ReactiveWriteGuard} beans before a single-row
 * write reaches its output port.
 *
 * <p>
 * Mixed into every reactive write service. The guards are subscribed one after
 * the other on the write's own chain — inside the transaction
 * {@link ReactiveServiceTransactional} opens around it — and the write is
 * subscribed only once all of them complete empty; the first error refuses it
 * and rolls the transaction back. A generated service supplies the guards
 * declared for its entity; a hand-written one inherits none.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * default Flow.Publisher<M> save(final M model) {
 *
 *     return transactional(guarded(new WriteAttempt.Create<>(model), () -> getReactiveOutputPortSave().save(model)));
 * }
 * }
 *
 * @param  <I> the identifier type of the written entity.
 * @param  <M> the model type the service writes.
 * @author     Malcolm Rozé
 * @see        ReactiveWriteGuard
 * @since      0.9.0
 */
public interface ReactiveServiceWriteGuarded<I, M> {

    /**
     * Returns the guards to consult, in the order they run.
     *
     * @return the guards; empty when the entity declares none.
     */
    default List<ReactiveWriteGuard<I, M>> getReactiveWriteGuards() {

        return List.of();
    }

    /**
     * Returns the write, subscribed only after every guard allowed the attempt.
     *
     * @param  <R>     the write's element type.
     * @param  attempt the write about to be performed.
     * @param  write   supplies the write; invoked only once the guards allowed it.
     * @return         the guarded write.
     */
    default <R> Flow.Publisher<R> guarded(final WriteAttempt<I, M> attempt, final Supplier<Flow.Publisher<R>> write) {

        final List<ReactiveWriteGuard<I, M>> guards = getReactiveWriteGuards();

        if (guards.isEmpty()) {

            return write.get();
        }
        final Mono<Void> allowed
            = Flux.fromIterable(guards).concatMap(guard -> ReactorFlow.toMono(guard.check(attempt))).then();

        return ReactorFlow.toFlow(allowed.thenMany(Flux.defer(() -> ReactorFlow.toFlux(write.get()))));
    }
}
