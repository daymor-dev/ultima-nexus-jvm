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

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllDeletedOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring service interface for streaming the trash of an entity whose rows belong to a subject.
 *
 * <p>
 * The scope-taking peer of {@link ReactiveServiceFindAllDeleted}: the trash holds only the deleted rows the caller's
 * scope may read. The scope-less overload resolves the system actor's scope and otherwise acts in the closed scope,
 * which lists nothing.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class NoteService implements ReactiveServiceFindAllDeletedOwned<UUID, Note> {
 *
 *     @Override
 *     public ReactiveOutputPortFindAllDeletedOwned<UUID, Note> getReactiveOutputPortFindAllDeletedOwned() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceFindAllDeleted
 * @since      0.9.0
 */
public interface ReactiveServiceFindAllDeletedOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>>
    extends ReactiveServiceActingScope, ReactiveServiceFindAllDeleted<I, M>,
    ReactiveInputPortFindAllDeletedOwned<I, M> {

    @Override
    default Flow.Publisher<M> findAllDeleted() {

        return asActor(this::findAllDeleted, ReactiveInputPortFindAllDeletedOwned.super::findAllDeleted);
    }
}
