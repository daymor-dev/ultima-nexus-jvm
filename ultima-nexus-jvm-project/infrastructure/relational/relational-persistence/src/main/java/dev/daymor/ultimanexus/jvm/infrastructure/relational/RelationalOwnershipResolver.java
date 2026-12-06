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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.Objects;
import java.util.Optional;

import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipResolver;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Turns an entity's declared ownership into the criteria narrowing a relational
 * query to the rows the current subject may reach.
 *
 * <p>
 * The reactive and JDBC peer of the generated JPA ownership specification.
 * Where the blocking stack composes its owner predicate through a
 * {@code Specification}, the relational backends have no such seam, so the
 * narrowing happens here and the generated adapter calls it on every read.
 * </p>
 *
 * <p>
 * Registry lookup is by entity name and returns {@link Optional#empty()} for an
 * entity that declared no ownership, so an un-owned entity keeps exactly the
 * criteria its caller asked for — the resolver is inert rather than restrictive
 * by default.
 * </p>
 *
 * <p>
 * The scope is resolved per call rather than cached: it depends on the
 * authenticated subject, and a cached one would serve the first caller's rows
 * to every later caller.
 * </p>
 *
 * {@snippet :
 *
 * Criteria scoped = ownershipResolver.narrow("Playlist", "account_id", requested);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalOwnershipCriteria
 * @since  0.9.0
 */
public class RelationalOwnershipResolver {

    /** The entity-name argument's name, for the null checks every entry point shares. */
    private static final String ENTITY_NAME_ARG = "entityName";

    /** The owner-column argument's name, for the null checks the criteria entry points share. */
    private static final String OWNER_COLUMN_ARG = "ownerColumn";

    /** The published-column argument's name, for the null checks the criteria entry points share. */
    private static final String PUBLISHED_COLUMN_ARG = "publishedColumn";

    /** The declared policies, keyed by entity name. */
    private final OwnershipRegistry registry;

    /** Resolves the declared policy into the current subject's scope. */
    private final OwnershipResolver resolver;

    /**
     * Creates a resolver over the declared policies.
     *
     * @param registry the declared policies; must not be {@code null}.
     * @param resolver the scope resolver; must not be {@code null}.
     */
    public RelationalOwnershipResolver(final OwnershipRegistry registry, final OwnershipResolver resolver) {

        this.registry = Objects.requireNonNull(registry, "registry");
        this.resolver = Objects.requireNonNull(resolver, "resolver");
    }

    /**
     * Narrows the caller's criteria to the rows the subject may reach.
     *
     * @param  entityName      the entity whose declaration to apply.
     * @param  ownerColumn     the column holding the row's owner.
     * @param  publishedColumn the column holding the published flag, empty when
     *                         the entity cannot be published.
     * @param  requested       the criteria the caller's filter produced.
     * @return                 the narrowed criteria, or {@code requested}
     *                         unchanged when the entity declares no ownership.
     */
    public Criteria narrow(
        final String entityName, final String ownerColumn, final String publishedColumn, final Criteria requested) {

        Objects.requireNonNull(entityName, ENTITY_NAME_ARG);
        Objects.requireNonNull(ownerColumn, OWNER_COLUMN_ARG);
        Objects.requireNonNull(publishedColumn, PUBLISHED_COLUMN_ARG);
        Objects.requireNonNull(requested, "requested");
        final Optional<OwnershipPolicy> declared = registry.policyFor(entityName);

        if (declared.isEmpty()) {

            return requested;
        }

        return RelationalOwnershipCriteria.and(requested, resolver.resolve(declared.get()), ownerColumn,
            publishedColumn);
    }

    /**
     * The owner criteria alone, for a lookup that carries no caller filter.
     *
     * <p>
     * Returns {@link Criteria#empty()} for an un-owned entity, which composes
     * into any query without narrowing it.
     * </p>
     *
     * @param  entityName      the entity whose declaration to apply.
     * @param  ownerColumn     the column holding the row's owner.
     * @param  publishedColumn the column holding the published flag, empty when
     *                         the entity cannot be published.
     * @return                 the owner criteria, never {@code null}.
     */
    public Criteria scoped(final String entityName, final String ownerColumn, final String publishedColumn) {

        Objects.requireNonNull(entityName, ENTITY_NAME_ARG);
        Objects.requireNonNull(ownerColumn, OWNER_COLUMN_ARG);
        Objects.requireNonNull(publishedColumn, PUBLISHED_COLUMN_ARG);

        return registry.policyFor(entityName)
            .map(policy -> RelationalOwnershipCriteria.scoped(resolve(policy), ownerColumn, publishedColumn))
            .orElseGet(Criteria::empty);
    }

    /**
     * Whether the subject may write the row the given owner value belongs to.
     *
     * <p>
     * A read out of scope is simply absent, but a write must be refused
     * explicitly: silently storing a row the caller cannot then see would
     * report success for work that never took effect.
     * </p>
     *
     * @param  entityName the entity whose declaration to apply.
     * @param  owner      the owner value the row carries, possibly
     *                    {@code null} for a shared row.
     * @return            {@code true} when the write is permitted.
     */
    public boolean permitsWrite(final String entityName, final Object owner) {

        Objects.requireNonNull(entityName, ENTITY_NAME_ARG);
        final Optional<OwnershipPolicy> declared = registry.policyFor(entityName);

        if (declared.isEmpty()) {

            return true;
        }
        final OwnershipScope scope = resolve(declared.get());

        if (owner == null) {

            return scope.mayWriteShared();
        }

        return owner.equals(scope.owner());
    }

    /**
     * The owner value a new row takes for the current subject.
     *
     * @param  entityName the entity whose declaration to apply.
     * @return            the owner to stamp, empty when the entity declares no
     *                    ownership or the subject owns nothing.
     */
    public Optional<Object> currentOwner(final String entityName) {

        Objects.requireNonNull(entityName, ENTITY_NAME_ARG);

        return registry.policyFor(entityName).map(this::resolve).flatMap(OwnershipScope::boundOwner);
    }

    private OwnershipScope resolve(final OwnershipPolicy policy) {

        return resolver.resolve(policy);
    }
}
