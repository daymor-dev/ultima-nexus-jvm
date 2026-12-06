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

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnerAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;

/**
 * Decides the owner of every row an entity with an owner of its own writes.
 *
 * <p>
 * The decision is {@link OwnerAccessor#claimFor(OwnershipScope, Object)}; a refusal
 * surfaces as a {@link RowOwnershipViolationException}, answered as {@code 403}.
 * </p>
 *
 * {@snippet :
 *
 * return getReactiveOutputPortSave().save(claimed(scope, model));
 * }
 *
 * @param  <M> The owned model type.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceParentClaims
 * @since      0.9.0
 */
public interface ReactiveServiceOwnerClaims<M> extends ReactiveServiceOwnedWrites<M>, OwnerAccessor<M> {

    /**
     * Returns the model as the caller may store it: carrying the caller's own
     * owner when it named none, or unchanged.
     *
     * @param  scope                          The caller's resolved scope.
     * @param  model                          The model as the request supplied it.
     * @return                                The model to store.
     * @throws RowOwnershipViolationException when the caller may not store a row
     *                                        with that owner.
     */
    default M claimed(final OwnershipScope scope, final M model) {

        return claimFor(scope, model).orElseThrow(() -> new RowOwnershipViolationException(getModelName()));
    }

    @Override
    default Mono<M> claiming(final OwnershipScope scope, final M model) {

        return Mono.fromSupplier(() -> claimed(scope, model));
    }
}
