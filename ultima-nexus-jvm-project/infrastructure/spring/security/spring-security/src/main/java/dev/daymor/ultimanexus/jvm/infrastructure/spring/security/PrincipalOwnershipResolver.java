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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipResolver;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Resolves row ownership from the authenticated principal's name.
 *
 * <p>
 * The default for an application whose owner column holds the subject's own
 * identifier — the name the token carries. An application whose owner is
 * something else (an account row's surrogate key, a customer number) declares
 * its own {@link OwnershipResolver} bean and every generated query on every
 * owned entity follows it, with no regeneration.
 * </p>
 *
 * <p>
 * Serves both the blocking and the reactive stack: it reads only
 * {@link SecurityContextAccessor}, which each stack implements for itself. An
 * anonymous request resolves to the shared rows the policy allows and nothing
 * else — never to an unrestricted scope, which is the failure the whole
 * capability exists to prevent. Rows other subjects published are read by an
 * authenticated subject only: publishing is visibility between subjects, not
 * publication to the open web.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipResolver resolver = new PrincipalOwnershipResolver(accessor);
 *
 * OwnershipScope scope = resolver.resolve(policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipResolver
 * @see    SecurityContextAccessor
 * @since  0.9.0
 */
public class PrincipalOwnershipResolver implements OwnershipResolver {

    /** The accessor returning the current principal. */
    private final SecurityContextAccessor accessor;

    /**
     * Supplies the lookups that find the rows other subjects granted the caller, asked when a policy declares grants.
     */
    private final Supplier<List<OwnershipGrantLookup>> grantLookups;

    /**
     * Creates a resolver backed by the supplied accessor, for applications whose entities declare no read
     * grants.
     *
     * @param accessor the security-context accessor; must not be {@code null}.
     */
    public PrincipalOwnershipResolver(final SecurityContextAccessor accessor) {

        this(accessor, List::of);
    }

    /**
     * Creates a resolver that also resolves the rows other subjects granted the caller.
     *
     * @param accessor the security-context accessor; must not be {@code null}.
     * @param lookups  supplies the grant lookups, one per store the grant entities live in.
     */
    public PrincipalOwnershipResolver(
        final SecurityContextAccessor accessor, final Supplier<List<OwnershipGrantLookup>> lookups) {

        this.accessor = Objects.requireNonNull(accessor, "accessor");
        this.grantLookups = Objects.requireNonNull(lookups, "lookups");
    }

    @Override
    public OwnershipScope resolve(final OwnershipPolicy policy) {

        Objects.requireNonNull(policy, "policy");
        final Optional<Principal> principal = accessor.currentPrincipal();

        if (principal.isEmpty()) {

            return policy.anonymousScope();
        }

        final OwnershipScope scope = policy.scopeFor(principal.get().name(), accessor.currentRoles());

        if (!policy.hasGrants()) {

            return scope;
        }
        return scope.withGranted(granted(policy, principal.get().name()));
    }

    @Override
    public @Nullable Supplier<List<Object>> grantRefresh(final OwnershipPolicy policy, final OwnershipScope scope) {

        final Object subject = scope.owner();

        if (!policy.hasGrants() || subject == null) {

            return null;
        }
        return () -> granted(policy, subject);
    }

    // Asked on every resolution rather than cached: a revoked grant, or one moved out of the status it holds
    // in, must stop opening the row on the very next call. A grant no lookup answers for fails the request
    // instead of serving the caller without it, which would hide rows they were granted.
    private List<Object> granted(final OwnershipPolicy policy, final Object subject) {

        final List<OwnershipGrantLookup> lookups = grantLookups.get();
        final Set<Object> ids = new LinkedHashSet<>();

        for (final OwnershipPolicy.ReadGrant grant: policy.grants()) {

            ids.addAll(lookupFor(lookups, grant).grantedTargets(grant, subject));
        }
        return new ArrayList<>(ids);
    }

    static OwnershipGrantLookup lookupFor(
        final List<OwnershipGrantLookup> lookups, final OwnershipPolicy.ReadGrant grant) {

        for (final OwnershipGrantLookup candidate: lookups) {

            if (candidate.supports(grant)) {

                return candidate;
            }
        }
        throw new IllegalStateException("The entity declares @OwnedBy(readableVia = ...) over "
            + grant.entityType()
            + " but no OwnershipGrantLookup answers for it: the read grants cannot be resolved, and serving "
            + "the caller without them would hide rows they were granted");
    }
}
