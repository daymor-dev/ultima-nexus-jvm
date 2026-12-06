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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnerAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;

/**
 * Decides the owner of every row an entity with an owner of its own writes.
 *
 * <p>
 * The row carries the caller's own owner when the request named none, and is
 * refused when it names an owner the caller may not store — see
 * {@link OwnerAccessor#claimFor(OwnershipScope, Object)}. A refusal surfaces as a
 * {@link RowOwnershipViolationException}, answered as {@code 403}.
 * </p>
 *
 * {@snippet :
 *
 * return ServiceSave.super.save(claimed(model));
 * }
 *
 * @param  <M> The owned model type.
 * @author     Malcolm Rozé
 * @see        ServiceParentClaims
 * @since      0.9.0
 */
public interface ServiceOwnerClaims<M> extends ServiceOwnedWrites<M>, OwnerAccessor<M> {

    /**
     * Returns the model as the caller may store it.
     *
     * <p>
     * A {@code null} scope means the entity declares no ownership at runtime, which
     * is a wiring state rather than a permission: the model is stored unchanged.
     * </p>
     *
     * @param  model                          The model as the request supplied it.
     * @return                                The model to store.
     * @throws RowOwnershipViolationException when the caller may not store a row
     *                                        with that owner.
     */
    @Override
    default M claimed(final M model) {

        final OwnershipScope scope = ownershipScope();

        if (scope == null) {

            return model;
        }

        return claimFor(scope, model).orElseThrow(() -> new RowOwnershipViolationException(getModelName()));
    }

    /**
     * Whether the owner a row carries is one the caller may write.
     *
     * <p>
     * A {@code null} scope means the entity declares no ownership at runtime, a
     * wiring state rather than a permission: the row is then writable whenever it
     * exists.
     * </p>
     *
     * @param  row a row loaded within the caller's read scope.
     * @return     {@code true} when the owner it carries is writable.
     */
    @Override
    default boolean writable(final M row) {

        final OwnershipScope scope = ownershipScope();
        return scope == null || scope.permitsWrite(ownerOf(row));
    }

    /**
     * Resolves the caller's scope for this entity.
     *
     * @return The scope, or {@code null} when the entity declares no ownership at
     *         runtime.
     */
    @Nullable
    OwnershipScope ownershipScope();
}
