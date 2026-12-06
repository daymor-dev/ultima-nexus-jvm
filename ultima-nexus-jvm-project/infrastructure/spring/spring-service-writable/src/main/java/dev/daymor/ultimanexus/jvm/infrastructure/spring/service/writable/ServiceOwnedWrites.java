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

import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;

/**
 * Decides whether a row an owned entity's service writes is one the caller may
 * store, and whether a row it loaded is one the caller may change.
 *
 * <p>
 * A create, a replacement and a patch each store a whole row, so each must answer
 * the same question: may the caller store it. Asking only on create leaves a
 * replacement free to move a row into somebody else's scope. How that is decided
 * depends on where the ownership comes from — {@link ServiceOwnerClaims} for an
 * entity with an owner of its own, {@link ServiceParentClaims} for one that
 * inherits it from its parent. A refusal surfaces as a
 * {@link RowOwnershipViolationException}, answered as {@code 403}, or as a
 * not-found when the row names a parent the caller may not write.
 * </p>
 *
 * {@snippet :
 *
 * return ServiceSave.super.save(claimed(model));
 * }
 *
 * @param  <M> The owned model type.
 * @author     Malcolm Rozé
 * @see        ServiceSaveOwned
 * @since      0.9.0
 */
public interface ServiceOwnedWrites<M> {

    /**
     * Returns the model as the caller may store it.
     *
     * @param  model                          The model as the request supplied it.
     * @return                                The model to store.
     * @throws RowOwnershipViolationException when the caller may not store the row.
     */
    M claimed(M model);

    /**
     * Whether the caller may change a row they can read.
     *
     * @param  row a row loaded within the caller's read scope.
     * @return     {@code true} when the caller may change it.
     */
    boolean writable(M row);

    /**
     * The entity name a refusal names.
     *
     * @return The model's simple name.
     */
    String getModelName();
}
