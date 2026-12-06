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
import java.util.function.Predicate;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The stored row an unowned conditional write (replace or delete) tests the caller's precondition against.
 *
 * <p>
 * The update and the delete service share this one read seam, so a conditional {@code PUT} and a conditional
 * {@code DELETE} load the row, report an unknown id and refuse a stale precondition the same way (RFC 9110 section
 * 13.1). The read port is a default that refuses with {@link PreconditionNotSupportedException} (HTTP 501), so a
 * store with no read side (a messaging or HTTP-client output adapter) answers a conditional request with a typed
 * refusal rather than an internal error; a service over a store that can read overrides it.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Item> checked = service.storedRow(id, snapshot -> snapshot.version() == 3L);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveServiceStoredRow<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveServiceVersionSnapshot<I, M> {

    /**
     * Returns the read port the conditional write loads the stored row through.
     *
     * <p>
     * The default refuses with {@link PreconditionNotSupportedException} (HTTP 501): a store with no read port cannot
     * test a caller's {@code If-Match} or {@code If-Unmodified-Since} against the stored row, and must not pretend to.
     * </p>
     *
     * @return                                   The reactive output port.
     * @throws PreconditionNotSupportedException always, in this default: the store has no read side.
     */
    default ReactiveOutputPortFindById<I, M> getReactiveOutputPortFindById() {

        throw new PreconditionNotSupportedException(getModelClass().getSimpleName());
    }

    /**
     * Loads the stored row and checks the caller's precondition against it.
     *
     * @param  id           The id of the row.
     * @param  precondition The guard evaluated against the stored row's snapshot.
     * @return              A {@link Mono} emitting the row, or a {@code NotFoundException} signal when the id
     *                      addresses no row, a {@code PreconditionFailedException} signal when the precondition
     *                      rejects it, or a {@link PreconditionNotSupportedException} signal when the store has no
     *                      read side.
     */
    default Mono<M> storedRow(final I id, final Predicate<VersionSnapshot> precondition) {

        return Flux.defer(() -> ReactorFlow.toFlux(getReactiveOutputPortFindById().findById(id)))
            .next()
            .switchIfEmpty(Mono.error(() -> new NotFoundException(getModelClass(), id)))
            .flatMap(row -> guardPrecondition(row, precondition));
    }
}
