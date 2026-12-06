/*
 * Copyright (C) 2026 daymor.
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

import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.writable.ReplaceIdentity;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Orders the refusal of a replacement that names another id after the lookup of the row it addresses.
 *
 * <p>
 * A conditional replace answers an empty result for a row that is absent, so a row the caller cannot reach (another
 * tenant's, another subject's) answers the same, whatever id the body carries. Only for a row the caller can see is
 * the body that names another id refused.
 * </p>
 *
 * {@snippet :
 *
 * Flux<Company> written = ReactiveReplaceVisibility.refusedOrAbsent(existsById(scope, id), refused);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveReplaceVisibility {

    private ReactiveReplaceVisibility() {

        // Not instantiable
    }

    /**
     * Returns the replace with the body id checked after the lookup: a replacement that names another id answers
     * as the absent row when the addressed row is not visible, and is refused when it is.
     *
     * @param  <I>    the identifier type.
     * @param  <M>    the written element type.
     * @param  id     the addressed identifier.
     * @param  model  the replacement.
     * @param  exists asks whether the addressed row is visible to the caller.
     * @param  write  the replace, run when the body names the addressed row or none.
     * @return        the write, an empty result, or an error carrying the refusal.
     */
    static <I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> Flux<M> checked(
        final I id, final M model, final Supplier<Flow.Publisher<Boolean>> exists,
        final Supplier<Flow.Publisher<M>> write) {

        try {

            ReplaceIdentity.require(id, model.getId(), model.getClass().getSimpleName());
        } catch (final InvalidInputException refused) {

            return refusedOrAbsent(exists.get(), refused);
        }
        return ReactorFlow.toFlux(write.get());
    }

    /**
     * Returns the answer to a refused replacement: the refusal when the addressed row is visible, nothing when not.
     *
     * @param  <M>     the written element type.
     * @param  exists  whether the addressed row is visible to the caller.
     * @param  refused the refusal of the body that names another id.
     * @return         an error carrying the refusal, or an empty result for a row the caller cannot reach.
     */
    static <M> Flux<M> refusedOrAbsent(final Flow.Publisher<Boolean> exists, final InvalidInputException refused) {

        return ReactorFlow.toFlux(exists).next().defaultIfEmpty(Boolean.FALSE).flatMapMany(visible -> {

            if (Boolean.TRUE.equals(visible)) {

                return Flux.<M>error(refused);
            }
            return Flux.<M>empty();
        });
    }
}
