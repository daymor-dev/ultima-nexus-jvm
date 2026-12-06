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
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortExistsById;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Fails a reactive write that addresses a row the store does not hold.
 *
 * <p>
 * The blocking services already refuse to update or delete an id that does not exist: their input
 * ports check {@code existsById} and throw {@link NotFoundException}, which the exception advice
 * renders as a {@code 404} problem detail. A reactive write cannot throw — the caller has no stack to
 * catch on — so the same rule is expressed as an error signal on the publisher instead, and the
 * reactive advice renders the same body.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public Flow.Publisher<Void> deleteById(final UUID id) {
 *
 *     return ReactiveNotFoundGuard.whenPresent(this, getModelClass(), id,
 *         () -> ReactiveInputPortDeleteById.super.deleteById(id));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    NotFoundException
 * @since  0.9.0
 */
public final class ReactiveNotFoundGuard {

    private ReactiveNotFoundGuard() {

        // Not instantiable
    }

    /**
     * Runs the write only when the id addresses an existing row, and signals
     * {@link NotFoundException} when it does not.
     *
     * {@snippet :
     * return ReactiveNotFoundGuard.whenPresent(this, getModelClass(), id,
     *     () -> ReactiveInputPortUpdateById.super.updateById(id, model));
     * }
     *
     * @param  <I>       The id type.
     * @param  <T>       The type the write emits.
     * @param  existence The port that answers whether the row is there.
     * @param  modelType The model class, which names the entity in the error.
     * @param  id        The id being written to.
     * @param  write     The write to run once the row is known to exist.
     * @return           The write's publisher, or one that errors with {@link NotFoundException}.
     */
    public static <I extends Comparable<? super I> & Serializable, T> Flow.Publisher<T> whenPresent(
        final ReactiveInputPortExistsById<I> existence, final Class<?> modelType, final I id,
        final Supplier<Flow.Publisher<T>> write) {

        return ReactorFlow.toFlow(
            ReactorFlow.toFlux(existence.existsById(id)).next().defaultIfEmpty(Boolean.FALSE).flatMapMany(exists -> {

                if (Boolean.TRUE.equals(exists)) {

                    return ReactorFlow.toFlux(write.get());
                }
                return Mono.error(new NotFoundException(modelType, id));
            }));
    }

    /**
     * Signals {@link NotFoundException} when a read finds no row, so an empty result becomes a
     * {@code 404} problem detail rather than an empty {@code 200}.
     *
     * {@snippet :
     * return ReactiveNotFoundGuard.orNotFound(ReactiveInputPortFindById.super.findById(id), getModelClass(), id);
     * }
     *
     * @param  <T>       The type the read emits.
     * @param  read      The read whose empty completion means the row is absent.
     * @param  modelType The model class, which names the entity in the error.
     * @param  id        The id being read.
     * @return           The read's publisher, erroring with {@link NotFoundException} when empty.
     */
    public static <
        T> Flow.Publisher<T> orNotFound(final Flow.Publisher<T> read, final Class<?> modelType, final Object id) {

        return ReactorFlow
            .toFlow(ReactorFlow.toFlux(read).switchIfEmpty(Mono.error(new NotFoundException(modelType, id))));
    }
}
