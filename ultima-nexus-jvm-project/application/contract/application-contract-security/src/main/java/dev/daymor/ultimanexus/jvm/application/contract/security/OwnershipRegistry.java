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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The row-ownership policies the application declared, keyed by entity name.
 *
 * <p>
 * Built once from every {@link EntityOwnershipContribution} on the context, so
 * a query seam can ask "is this entity owned, and by which property" without
 * being generated against the entity. One registry therefore serves every owned
 * entity on both the blocking and the reactive stack.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipRegistry registry = OwnershipRegistry.of(contributions);
 *
 * Optional<OwnershipPolicy> policy = registry.policyFor("Tag");
 * }
 *
 * <p>
 * An entity owned through a parent is registered with its parent's policy, so a
 * query seam resolves the same scope for the child as for the parent it hangs
 * off.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EntityOwnershipContribution
 * @since  0.9.0
 */
public final class OwnershipRegistry {

    /** The empty registry, for an application declaring no ownership at all. */
    private static final OwnershipRegistry NOTHING_OWNED = new OwnershipRegistry(Map.of());

    /** The declared policies, keyed by entity simple name. */
    private final Map<String, OwnershipPolicy> policies;

    private OwnershipRegistry(final Map<String, OwnershipPolicy> policies) {

        this.policies = policies;
    }

    /**
     * Returns the registry holding no policy at all.
     *
     * @return the empty registry.
     */
    public static OwnershipRegistry empty() {

        return NOTHING_OWNED;
    }

    /**
     * Builds the registry from the contributions on the context.
     *
     * @param  contributions every generated ownership contribution.
     * @return               the registry, never {@code null}.
     */
    public static OwnershipRegistry of(final Iterable<EntityOwnershipContribution> contributions) {

        Objects.requireNonNull(contributions, "contributions");
        final Map<String, OwnershipPolicy> resolved = new LinkedHashMap<>();

        for (final EntityOwnershipContribution contribution: contributions) {

            resolved.put(contribution.entityName(), contribution.policy());
        }

        if (resolved.isEmpty()) {

            return NOTHING_OWNED;
        }
        resolved.replaceAll((entityName, policy) -> substituteParent(entityName, policy, resolved));

        return new OwnershipRegistry(Collections.unmodifiableMap(resolved));
    }

    private static OwnershipPolicy substituteParent(
        final String entityName, final OwnershipPolicy policy, final Map<String, OwnershipPolicy> declared) {

        if (!policy.awaitsParent()) {

            return policy;
        }
        final OwnershipPolicy parent = declared.get(policy.parent());

        if (parent == null || parent.derived()) {

            throw new IllegalStateException(entityName
                + " is owned through "
                + policy.parent()
                + ", which declares no @OwnedBy of its own: ownership is inherited from a directly owned parent only");
        }

        return parent.reachedThrough(policy.through(), policy.parent());
    }

    /**
     * Returns the policy declared for the named entity.
     *
     * @param  entityName the entity's simple name.
     * @return            the policy, or {@link Optional#empty()} when the
     *                    entity declared no ownership.
     */
    public Optional<OwnershipPolicy> policyFor(final String entityName) {

        return Optional.ofNullable(policies.get(entityName));
    }

    /**
     * Whether any entity in the application declared ownership.
     *
     * @return {@code true} when at least one policy is registered.
     */
    public boolean declared() {

        return !policies.isEmpty();
    }
}
