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

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;

/**
 * Decides whether a row an owned entity's service writes is one the caller may
 * store.
 *
 * <p>
 * A create, a replacement and a patch each store a whole row, so each must answer
 * the same question: may the caller store it. Asking only on create leaves a
 * replacement free to move a row into somebody else's scope, or to publish it to
 * everybody by clearing its owner. How that is decided depends on where the
 * ownership comes from — {@link ReactiveServiceOwnerClaims} for an entity with an
 * owner of its own, {@link ReactiveServiceParentClaims} for one that inherits it
 * from its parent, which needs the store to answer and is therefore asynchronous.
 * A refusal surfaces as a {@link RowOwnershipViolationException}, answered as
 * {@code 403}.
 * </p>
 *
 * {@snippet :
 *
 * return claiming(scope, model).flatMapMany(owned -> save(owned));
 * }
 *
 * @param  <M> The owned model type.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceSaveOwned
 * @since      0.9.0
 */
public interface ReactiveServiceOwnedWrites<M> {

    /**
     * Returns the model as the caller may store it, or an error when the caller
     * may not store it.
     *
     * @param  scope The caller's resolved scope.
     * @param  model The model as the request supplied it.
     * @return       A publisher emitting the model to store, or failing with a
     *               {@link RowOwnershipViolationException} when the caller may
     *               not store a row like it.
     */
    Mono<M> claiming(OwnershipScope scope, M model);

    /**
     * The entity name a refusal names.
     *
     * @return The model's simple name.
     */
    String getModelName();
}
