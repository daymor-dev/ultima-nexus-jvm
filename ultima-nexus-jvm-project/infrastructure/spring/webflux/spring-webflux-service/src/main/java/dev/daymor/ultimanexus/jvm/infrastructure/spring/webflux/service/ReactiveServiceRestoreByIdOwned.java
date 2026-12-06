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

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortRestoreByIdOwned;

/**
 * Reactive Spring service interface for restoring a soft-deleted entity whose rows belong to a subject, running the
 * write in a transaction.
 *
 * <p>
 * The scope-taking peer of {@link ReactiveServiceRestoreById}. The restore runs in the caller's writable scope, so an
 * id belonging to somebody else is not found and a subject can never bring back — or learn of — another subject's
 * deleted row. The scope-less overload resolves the system actor's scope (a job or a consumer acting without a
 * request) and otherwise acts in the closed scope, which finds nothing.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class NoteService implements ReactiveServiceRestoreByIdOwned<UUID> {
 *
 *     @Override
 *     public ReactiveOutputPortRestoreByIdOwned<UUID> getReactiveOutputPortRestoreByIdOwned() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceRestoreById
 * @since      0.9.0
 */
public interface ReactiveServiceRestoreByIdOwned<I extends Comparable<? super I> & Serializable>
    extends ReactiveServiceActingScope, ReactiveServiceRestoreById<I>, ReactiveInputPortRestoreByIdOwned<I> {

    @Override
    default Flow.Publisher<Void> restoreById(final OwnershipScope scope, final I id) {

        return transactional(ReactiveInputPortRestoreByIdOwned.super.restoreById(scope, id));
    }

    @Override
    default Flow.Publisher<Void> restoreById(final I id) {

        return asActor(scope -> restoreById(scope, id), () -> ReactiveServiceRestoreById.super.restoreById(id));
    }
}
