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

import java.util.List;
import java.util.Objects;

import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;

/**
 * Narrows an R2DBC entity to the rows whose parent the caller may reach, for an
 * entity owned through that parent.
 *
 * <p>
 * Spring Data's {@link Criteria} has no sub-select, so a child cannot be narrowed
 * by a condition on its parent's columns inside one statement. The parent rows
 * the scope reaches are therefore resolved first, with the parent's own ownership
 * predicate, and the child is narrowed by {@code foreign key IN (those ids)}. The
 * ids are resolved per request and bound as parameters, so the cost grows with the
 * number of parents the caller can reach; keep the reachable parent set modest on
 * this store, or store the entity with JPA, jOOQ or Spring Data JDBC, which narrow
 * by the parent in the statement itself. A scope that reaches no parent yields a
 * condition no row satisfies.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcParentReach reach = new R2dbcParentReach(template, ownership, "Playlist", PlaylistEntity.class, "playlist_id",
 *     "\"owner\"", "\"shared\"");
 *
 * Mono<Criteria> entries = reach.reachable(scope).map(parents -> Criteria.where("id").is(id).and(parents));
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOwnershipResolver
 * @since  0.9.0
 */
public final class R2dbcParentReach {

    /** The identifier column of the parent. */
    private static final String ID_COLUMN = "id";

    /** The name a missing scope is reported under. */
    private static final String SCOPE_ARG = "scope";

    /** The template the parent rows are read through. */
    private final R2dbcEntityOperations template;

    /** Renders the parent's own owner predicate. */
    private final R2dbcOwnershipResolver ownership;

    /** The parent's simple name, which keys its policy. */
    private final String parentName;

    /** The parent's entity class. */
    private final Class<?> parentType;

    /** The child's column holding the parent's identifier. */
    private final String foreignKeyColumn;

    /** The parent's owner column. */
    private final String parentOwnerColumn;

    /** The parent's published column, empty when its rows cannot be published. */
    private final String parentPublishedColumn;

    /**
     * Creates the narrowing for one child entity.
     *
     * @param entityTemplate        the template the parent rows are read through.
     * @param ownershipResolver     the resolver rendering the parent's own predicate.
     * @param parentEntityName      the parent's simple name, which keys its policy.
     * @param parentEntityType      the parent's entity class.
     * @param childForeignKeyColumn the child's column holding the parent's id.
     * @param ownerColumn           the parent's owner column.
     * @param publishedColumn       the parent's published column, empty when its rows
     *                              cannot be published.
     */
    public R2dbcParentReach(
        final R2dbcEntityOperations entityTemplate, final R2dbcOwnershipResolver ownershipResolver,
        final String parentEntityName, final Class<?> parentEntityType, final String childForeignKeyColumn,
        final String ownerColumn, final String publishedColumn) {

        this.template = Objects.requireNonNull(entityTemplate, "entityTemplate");
        this.ownership = Objects.requireNonNull(ownershipResolver, "ownershipResolver");
        this.parentName = Objects.requireNonNull(parentEntityName, "parentEntityName");
        this.parentType = Objects.requireNonNull(parentEntityType, "parentEntityType");
        this.foreignKeyColumn = Objects.requireNonNull(childForeignKeyColumn, "childForeignKeyColumn");
        this.parentOwnerColumn = Objects.requireNonNull(ownerColumn, "ownerColumn");
        this.parentPublishedColumn = Objects.requireNonNull(publishedColumn, "publishedColumn");
    }

    /**
     * The condition on the child's own columns that admits the children of the
     * parents the scope reaches.
     *
     * @param  scope the caller's scope on the parent.
     * @return       a publisher emitting the condition, which no row satisfies when
     *               the scope reaches no parent.
     */
    public Mono<Criteria> reachable(final OwnershipScope scope) {

        Objects.requireNonNull(scope, SCOPE_ARG);

        if (scope.matchesNothing()) {

            return Mono.just(nothing());
        }

        return parentIds(scope).map(ids -> {

            if (ids.isEmpty()) {

                return nothing();
            }
            return Criteria.where(foreignKeyColumn).in(ids);
        });
    }

    /**
     * The condition admitting the children of the parents the scope reaches,
     * conjoined with a caller's own condition.
     *
     * @param  scope     the caller's scope on the parent.
     * @param  requested the condition the caller asked for.
     * @return           a publisher emitting the conjunction, so the narrowing holds
     *                   whatever the request combines with {@code OR}.
     */
    public Mono<Criteria> narrow(final OwnershipScope scope, final Criteria requested) {

        Objects.requireNonNull(requested, "requested");

        return reachable(scope).map(reached -> RelationalConjunction.conjoin(requested, reached));
    }

    /**
     * Whether the parent exists within the rows the caller may write.
     *
     * @param  scope    the caller's scope on the parent; only its writable part
     *                  decides.
     * @param  parentId the identifier the child names as its parent.
     * @return          a publisher emitting {@code true} when the caller may write
     *                  the parent.
     */
    public Mono<Boolean> writable(final OwnershipScope scope, final Object parentId) {

        Objects.requireNonNull(scope, SCOPE_ARG);
        Objects.requireNonNull(parentId, "parentId");
        final Criteria parent = Criteria.where(ID_COLUMN)
            .is(parentId)
            .and(ownership.scoped(parentName, parentOwnerColumn, parentPublishedColumn, scope.writable()));

        return template.exists(Query.query(parent), parentType);
    }

    private Mono<List<Object>> parentIds(final OwnershipScope scope) {

        final RelationalPersistentEntity<?> mapped
            = template.getConverter().getMappingContext().getRequiredPersistentEntity(parentType);
        final Criteria parents = ownership.scoped(parentName, parentOwnerColumn, parentPublishedColumn, scope);

        return template.select(Query.query(parents), parentType)
            .map(row -> mapped.getIdentifierAccessor(row).getRequiredIdentifier())
            .collectList();
    }

    // Null is neither equal nor unequal to anything, so the pair is unsatisfiable for every row,
    // including a child whose foreign key is null.
    private Criteria nothing() {

        return Criteria.where(foreignKeyColumn).isNull().and(foreignKeyColumn).isNotNull();
    }
}
