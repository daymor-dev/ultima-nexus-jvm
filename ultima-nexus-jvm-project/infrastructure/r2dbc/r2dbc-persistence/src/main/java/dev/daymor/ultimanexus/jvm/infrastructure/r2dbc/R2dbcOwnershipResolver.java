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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.Objects;
import java.util.Optional;

import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalOwnershipCriteria;

/**
 * Narrows a reactive query to the rows a caller may reach.
 *
 * <p>
 * The reactive counterpart of the blocking relational resolver, and it takes the
 * scope as an argument rather than resolving one. That is not a stylistic choice:
 * a generated reactive adapter is subscribed by the R2DBC client's own pipeline,
 * detached from the request's chain. At the point it builds its criteria the
 * Reactor context is empty — not merely missing the security key, but carrying no
 * keys at all — and no thread-local survives either. Anything resolved here comes
 * back anonymous and narrows to {@code owner IS NULL}, so every caller sees the
 * shared rows and none of their own.
 * </p>
 *
 * <p>
 * That failure degrades to <em>denial</em> rather than disclosure, with no error
 * and no {@code 403}: it reads exactly like an empty table, and a test asserting
 * one caller cannot see another's rows passes while the capability is wholly
 * inert. The caller therefore resolves the scope on the request's own thread, at
 * the input port, and hands it down as data.
 * </p>
 *
 * {@snippet :
 *
 * Criteria scoped = ownership.narrow("Playlist", "account_id", scope, requested);
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationalOwnershipCriteria
 * @since  0.9.0
 */
public class R2dbcOwnershipResolver {

    /** The entity-name argument's name, for the null checks every entry point shares. */
    private static final String ENTITY_NAME_ARG = "entityName";

    /** The owner-column argument's name, for the null checks the criteria entry points share. */
    private static final String OWNER_COLUMN_ARG = "ownerColumn";

    /** The published-column argument's name, for the null checks both entry points share. */
    private static final String PUBLISHED_COLUMN_ARG = "publishedColumn";

    /** The scope argument's name, for the null checks the scope-taking entry points share. */
    private static final String SCOPE_ARG = "scope";

    /** The requested-criteria argument's name. */
    private static final String REQUESTED_ARG = "requested";

    /** The declared policies, keyed by entity name. */
    private final OwnershipRegistry registry;

    /**
     * Creates a resolver over the declared policies.
     *
     * @param registry the declared policies; must not be {@code null}.
     */
    public R2dbcOwnershipResolver(final OwnershipRegistry registry) {

        this.registry = Objects.requireNonNull(registry, "registry");
    }

    /**
     * Narrows the caller's criteria to the rows a resolved scope admits.
     *
     * <p>
     * The scope is supplied rather than resolved, which is what makes the
     * narrowing work at all. A reactive adapter is subscribed by its database
     * client's own pipeline, detached from the request: resolving the caller at
     * this point reads an empty context and narrows to {@code owner IS NULL},
     * so every caller sees the shared rows and none of their own. The caller
     * resolves the scope while still on the request's thread and passes it here
     * as data.
     * </p>
     *
     * @param  entityName      the entity whose declaration to apply.
     * @param  ownerColumn     the column holding the row's owner.
     * @param  publishedColumn the column holding the published flag, empty when
     *                         the entity cannot be published.
     * @param  scope           the rows the caller may reach, resolved by the
     *                         caller.
     * @param  requested       the criteria the caller's filter produced.
     * @return                 the narrowed criteria, or {@code requested}
     *                         unchanged when the entity declares no ownership.
     */
    public Criteria narrow(
        final String entityName, final String ownerColumn, final String publishedColumn, final OwnershipScope scope,
        final Criteria requested) {

        Objects.requireNonNull(entityName, ENTITY_NAME_ARG);
        Objects.requireNonNull(ownerColumn, OWNER_COLUMN_ARG);
        Objects.requireNonNull(publishedColumn, PUBLISHED_COLUMN_ARG);
        Objects.requireNonNull(scope, SCOPE_ARG);
        Objects.requireNonNull(requested, REQUESTED_ARG);

        final Optional<OwnershipPolicy> policy = registry.policyFor(entityName);

        if (policy.isEmpty()) {

            return requested;
        }

        return RelationalOwnershipCriteria.and(requested, scope, ownerColumn, publishedColumn,
            policy.get().partyColumn());
    }

    /**
     * The owner criteria alone for a resolved scope, for a lookup that carries no
     * caller filter.
     *
     * @param  entityName      the entity whose declaration to apply.
     * @param  ownerColumn     the column holding the row's owner.
     * @param  publishedColumn the column holding the published flag, empty when
     *                         the entity cannot be published.
     * @param  scope           the rows the caller may reach, resolved by the
     *                         caller.
     * @return                 the owner criteria, or {@link Criteria#empty()}
     *                         when the entity declares no ownership.
     */
    public Criteria scoped(
        final String entityName, final String ownerColumn, final String publishedColumn, final OwnershipScope scope) {

        Objects.requireNonNull(entityName, ENTITY_NAME_ARG);
        Objects.requireNonNull(ownerColumn, OWNER_COLUMN_ARG);
        Objects.requireNonNull(publishedColumn, PUBLISHED_COLUMN_ARG);
        Objects.requireNonNull(scope, SCOPE_ARG);

        final Optional<OwnershipPolicy> policy = registry.policyFor(entityName);

        if (policy.isEmpty()) {

            return Criteria.empty();
        }

        return RelationalOwnershipCriteria.scoped(scope, ownerColumn, publishedColumn, policy.get().partyColumn());
    }
}
