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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalOwnershipCriteria;

/**
 * Deletes every R2DBC row an owner owns, dependent rows first.
 *
 * <p>
 * R2DBC has no mapping layer that cascades, so the rows that depend on an owned row
 * through a cascading relationship are named by the caller as {@link Dependent}
 * entries and deleted by the foreign key that points at the owned rows, before the
 * owned rows themselves. Nothing here opens a transaction: the returned publisher
 * joins the one of the subscription it is composed into.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Long> removed = R2dbcOwnerErasure.erase(template, PlaylistEntity.class, "\"owner\"", "alice",
 *     List.of(new R2dbcOwnerErasure.Dependent(PlaylistEntryEntity.class, "playlist_id")));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcOwnerErasure {

    /** The template argument's name. */
    private static final String TEMPLATE_ARG = "template";

    /** The entity-type argument's name. */
    private static final String ENTITY_TYPE_ARG = "entityType";

    /** The reach argument's name. */
    private static final String REACH_ARG = "reach";

    /** The id-type argument's name. */
    private static final String ID_TYPE_ARG = "idType";

    /** The owner-column argument's name. */
    private static final String OWNER_COLUMN_ARG = "ownerColumn";

    /** The owner argument's name. */
    private static final String OWNER_ARG = "owner";

    private R2dbcOwnerErasure() {

        // Not instantiable
    }

    /**
     * Deletes the owner's rows of one entity and the rows that depend on them.
     *
     * @param  template    the entity template of the surrounding transaction.
     * @param  entityType  the owned entity class.
     * @param  ownerColumn the column holding a row's owner.
     * @param  owner       the owner value the rows carry.
     * @param  dependents  the rows to delete first, empty when none depend on the owned ones.
     * @return             how many owned rows were deleted, dependents not counted.
     */
    public static Mono<Long> erase(
        final R2dbcEntityOperations template, final Class<?> entityType, final String ownerColumn, final Object owner,
        final List<Dependent> dependents) {

        Objects.requireNonNull(template, TEMPLATE_ARG);
        Objects.requireNonNull(entityType, ENTITY_TYPE_ARG);
        Objects.requireNonNull(ownerColumn, OWNER_COLUMN_ARG);
        Objects.requireNonNull(owner, OWNER_ARG);
        final Query owned
            = Query.query(RelationalOwnershipCriteria.scoped(OwnershipScope.ownedOnly(owner), ownerColumn, ""));

        if (dependents.isEmpty()) {

            return template.delete(owned, entityType);
        }

        final RelationalPersistentEntity<?> mapped
            = template.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);

        return template.select(owned, entityType)
            .map(row -> mapped.getIdentifierAccessor(row).getRequiredIdentifier())
            .collectList()
            .flatMap(ids -> deleteDependentsThenOwned(template, entityType, owned, ids, dependents));
    }

    /**
     * Deletes the rows of an entity owned through a parent whose parent the owner owns.
     *
     * <p>
     * Such an entity has no owner column of its own, so the parents the owner owns
     * are resolved first and its rows are deleted by the foreign key pointing at them.
     * </p>
     *
     * {@snippet :
     *
     * Mono<Long> removed = R2dbcOwnerErasure.eraseThroughParent(template, PlaylistEntryEntity.class, reach, "alice");
     * }
     *
     * @param  template   the entity template of the surrounding transaction.
     * @param  entityType the entity class owned through its parent.
     * @param  reach      the narrowing of the entity to the rows whose parent is reached.
     * @param  owner      the owner value the parents carry.
     * @return            how many rows were deleted.
     */
    public static Mono<Long> eraseThroughParent(
        final R2dbcEntityOperations template, final Class<?> entityType, final R2dbcParentReach reach,
        final Object owner) {

        Objects.requireNonNull(template, TEMPLATE_ARG);
        Objects.requireNonNull(entityType, ENTITY_TYPE_ARG);
        Objects.requireNonNull(reach, REACH_ARG);
        Objects.requireNonNull(owner, OWNER_ARG);

        return reach.reachable(OwnershipScope.ownedOnly(owner))
            .flatMap(owned -> template.delete(Query.query(owned), entityType));
    }

    /**
     * Reads the ids of the owner's rows of one entity, so work that hangs off them, such as stored files, can
     * be removed before the rows go.
     *
     * {@snippet :
     *
     * Mono<List<UUID>> ids = R2dbcOwnerErasure.ownedIds(template, NoteEntity.class, UUID.class, "\"owner\"", "alice");
     * }
     *
     * @param  <K>         the id type.
     * @param  template    the entity template of the surrounding transaction.
     * @param  entityType  the owned entity class.
     * @param  idType      the id's Java type.
     * @param  ownerColumn the column holding a row's owner.
     * @param  owner       the owner value the rows carry.
     * @return             the ids of the owner's rows.
     */
    public static <K> Mono<List<K>> ownedIds(
        final R2dbcEntityOperations template, final Class<?> entityType, final Class<K> idType,
        final String ownerColumn, final Object owner) {

        Objects.requireNonNull(template, TEMPLATE_ARG);
        Objects.requireNonNull(entityType, ENTITY_TYPE_ARG);
        Objects.requireNonNull(idType, ID_TYPE_ARG);
        Objects.requireNonNull(ownerColumn, OWNER_COLUMN_ARG);
        Objects.requireNonNull(owner, OWNER_ARG);
        final Query owned
            = Query.query(RelationalOwnershipCriteria.scoped(OwnershipScope.ownedOnly(owner), ownerColumn, ""));

        return idsOf(template, entityType, idType, owned);
    }

    /**
     * Reads the ids of the rows of an entity owned through a parent whose parent the owner owns.
     *
     * @param  <K>        the id type.
     * @param  template   the entity template of the surrounding transaction.
     * @param  entityType the entity class owned through its parent.
     * @param  idType     the id's Java type.
     * @param  reach      the narrowing of the entity to the rows whose parent is reached.
     * @param  owner      the owner value the parents carry.
     * @return            the ids of the rows going with the owner's parents.
     */
    public static <K> Mono<List<K>> ownedIdsThroughParent(
        final R2dbcEntityOperations template, final Class<?> entityType, final Class<K> idType,
        final R2dbcParentReach reach, final Object owner) {

        Objects.requireNonNull(template, TEMPLATE_ARG);
        Objects.requireNonNull(entityType, ENTITY_TYPE_ARG);
        Objects.requireNonNull(idType, ID_TYPE_ARG);
        Objects.requireNonNull(reach, REACH_ARG);
        Objects.requireNonNull(owner, OWNER_ARG);

        return reach.reachable(OwnershipScope.ownedOnly(owner))
            .flatMap(owned -> idsOf(template, entityType, idType, Query.query(owned)));
    }

    private static <K> Mono<List<K>> idsOf(
        final R2dbcEntityOperations template, final Class<?> entityType, final Class<K> idType, final Query owned) {

        final RelationalPersistentEntity<?> mapped
            = template.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);

        return template.select(owned, entityType)
            .map(row -> idType.cast(mapped.getIdentifierAccessor(row).getRequiredIdentifier()))
            .collectList();
    }

    private static Mono<Long> deleteDependentsThenOwned(
        final R2dbcEntityOperations template, final Class<?> entityType, final Query owned, final List<Object> ids,
        final List<Dependent> dependents) {

        if (ids.isEmpty()) {

            return Mono.just(0L);
        }

        return Flux.fromIterable(dependents)
            .concatMap(dependent -> template.delete(Query.query(Criteria.where(dependent.foreignKeyColumn()).in(ids)),
                dependent.type()))
            .then(template.delete(owned, entityType));
    }

    /**
     * A row type that depends on the owned rows through a cascading relationship.
     *
     * @param type             the dependent entity class.
     * @param foreignKeyColumn the column of the dependent table referencing the owned row.
     */
    public record Dependent(Class<?> type, String foreignKeyColumn) {

        /**
         * Canonical constructor rejecting missing parts.
         *
         * @param type             the dependent entity class.
         * @param foreignKeyColumn the column referencing the owned row.
         */
        public Dependent {

            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(foreignKeyColumn, "foreignKeyColumn");
        }
    }
}
