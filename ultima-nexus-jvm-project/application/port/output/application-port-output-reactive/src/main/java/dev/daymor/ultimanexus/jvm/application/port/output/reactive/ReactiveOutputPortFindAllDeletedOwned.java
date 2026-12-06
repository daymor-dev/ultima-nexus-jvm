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

package dev.daymor.ultimanexus.jvm.application.port.output.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port for streaming the soft-deleted entities of an owned entity type, narrowed to the caller's
 * rows.
 *
 * <p>
 * The scope-taking peer of {@link ReactiveOutputPortFindAllDeleted}: the trash lists only the deleted rows the scope
 * reaches, so one subject never sees what another subject deleted. The scope-less method lists nothing, because it
 * acts in the closed scope.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Note> trash = port.findAllDeleted(scope);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortFindAllDeleted
 * @since      0.9.0
 */
public interface ReactiveOutputPortFindAllDeletedOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveOutputPortFindAllDeleted<I, M> {

    /**
     * Streams the soft-deleted models the scope reaches.
     *
     * @param  scope The caller's scope.
     * @return       A publisher emitting those models in identifier order.
     */
    Flow.Publisher<M> findAllDeleted(OwnershipScope scope);

    /**
     * Streams nothing: with no caller there is no row the closed scope may read.
     *
     * @return An empty publisher.
     */
    @Override
    default Flow.Publisher<M> findAllDeleted() {

        return findAllDeleted(OwnershipScope.closed());
    }
}
