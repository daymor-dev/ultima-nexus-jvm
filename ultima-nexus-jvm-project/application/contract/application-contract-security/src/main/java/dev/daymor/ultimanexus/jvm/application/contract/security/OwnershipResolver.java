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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/**
 * Resolves the rows the current subject may reach on an owned entity.
 *
 * <p>
 * The one place the identity of an owner is decided. An application whose
 * owner column holds something other than the principal's name — an account
 * row's identifier, a tenant, a customer number — substitutes its own
 * implementation, and every generated query on every owned entity follows it
 * without regeneration.
 * </p>
 *
 * <p>
 * Implementations must resolve an anonymous request to a scope that admits
 * nothing but the shared rows the policy allows. Returning an unrestricted
 * scope because no subject was bound would defeat the capability at exactly
 * the moment it matters.
 * </p>
 *
 * {@snippet :
 * OwnershipScope scope = resolver.resolve(policy);
 *
 * if (scope.matchesNothing()) {
 *
 *     return Page.empty();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipScope
 * @since  0.9.0
 */
public interface OwnershipResolver {

    /**
     * Resolves the scope the current subject has on an entity carrying the
     * given policy.
     *
     * @param  policy what the entity declared.
     * @return        the rows in scope, never {@code null}.
     */
    OwnershipScope resolve(OwnershipPolicy policy);

    /**
     * Re-asks which rows other subjects granted the subject a scope was resolved for, without the request that
     * resolved it.
     *
     * <p>
     * A long-lived subscription (the change feed) outlives the request that opened it, and a grant revoked in
     * the meantime must stop opening the row's changes. The supplier returned is safe to call from any thread:
     * it holds the subject, not the security context.
     * </p>
     *
     * @param  policy what the entity declared.
     * @param  scope  the scope {@link #resolve(OwnershipPolicy)} returned.
     * @return        the supplier of the granted identifiers, or {@code null} when the scope holds none that can
     *                change.
     */
    default @Nullable Supplier<List<Object>> grantRefresh(final OwnershipPolicy policy, final OwnershipScope scope) {

        return null;
    }
}
