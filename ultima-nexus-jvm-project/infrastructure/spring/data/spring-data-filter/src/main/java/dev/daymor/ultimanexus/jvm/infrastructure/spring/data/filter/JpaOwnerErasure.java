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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.List;
import java.util.Objects;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.CriteriaUpdate;
import jakarta.persistence.criteria.Root;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Removes every JPA row an owner owns, through the entity manager so the mapping's
 * own cascades run.
 *
 * <p>
 * The rows are loaded by the same predicate that narrows a read to their owner and
 * removed one by one, rather than by a bulk {@code DELETE}: a bulk statement skips
 * {@code cascade = REMOVE}, {@code orphanRemoval} and lifecycle callbacks, which is
 * how an erasure leaves dependent rows behind. It joins the surrounding
 * transaction and opens none.
 * </p>
 *
 * <p>
 * Rows of the entity may reference each other (a category and its parent). The database
 * checks each {@code DELETE} as it runs, so removing one referenced row before the rows
 * pointing at it is refused. The properties naming the entity's own type are therefore
 * set to {@code null} on the owner's rows first, in one statement, and the rows are
 * removed in any order afterwards.
 * </p>
 *
 * {@snippet :
 *
 * long removed = JpaOwnerErasure.erase(entityManager, NoteEntity.class, policy, "alice");
 *
 * long categories = JpaOwnerErasure.erase(entityManager, CategoryEntity.class, policy, "alice", "parent");
 *
 * List<UUID> noteIds = JpaOwnerErasure.ownedIds(entityManager, NoteEntity.class, UUID.class, policy, "alice");
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipSpecifications
 * @since  0.9.0
 */
public final class JpaOwnerErasure {

    /** The entity-manager argument's name. */
    private static final String MANAGER_ARG = "manager";

    /** The entity-type argument's name. */
    private static final String ENTITY_TYPE_ARG = "entityType";

    /** The policy argument's name. */
    private static final String POLICY_ARG = "policy";

    /** The owner argument's name. */
    private static final String OWNER_ARG = "owner";

    private JpaOwnerErasure() {

        // Not instantiable
    }

    /**
     * Removes the owner's rows of one entity.
     *
     * @param  <E>            the entity type.
     * @param  manager        the entity manager of the surrounding transaction.
     * @param  entityType     the entity class.
     * @param  policy         what the entity declared about ownership.
     * @param  owner          the owner value the rows carry.
     * @param  selfReferences the entity's properties referencing its own type, detached before the rows go.
     * @return                how many rows were removed.
     */
    public static <E> long erase(
        final EntityManager manager, final Class<E> entityType, final OwnershipPolicy policy, final Object owner,
        final String... selfReferences) {

        Objects.requireNonNull(manager, MANAGER_ARG);
        Objects.requireNonNull(entityType, ENTITY_TYPE_ARG);
        Objects.requireNonNull(policy, POLICY_ARG);
        Objects.requireNonNull(owner, OWNER_ARG);
        final CriteriaBuilder builder = manager.getCriteriaBuilder();

        for (final String property: selfReferences) {

            detach(manager, builder, entityType, policy, owner, property);
        }
        final CriteriaQuery<E> query = builder.createQuery(entityType);
        final Root<E> root = query.from(entityType);
        query.select(root)
            .where(OwnershipSpecifications.predicate(root, builder, OwnershipScope.ownedOnly(owner), policy));
        final List<E> rows = manager.createQuery(query).getResultList();

        rows.forEach(manager::remove);
        manager.flush();

        return rows.size();
    }

    /**
     * Reads the ids of the owner's rows of one entity, so work that hangs off them, such as stored
     * files, can be removed before the rows go.
     *
     * @param  <E>        the entity type.
     * @param  <K>        the id type.
     * @param  manager    the entity manager of the surrounding transaction.
     * @param  entityType the entity class.
     * @param  idType     the id's Java type.
     * @param  policy     what the entity declared about ownership.
     * @param  owner      the owner value the rows carry.
     * @return            the ids of the owner's rows.
     */
    public static <E, K> List<K> ownedIds(
        final EntityManager manager, final Class<E> entityType, final Class<K> idType, final OwnershipPolicy policy,
        final Object owner) {

        Objects.requireNonNull(manager, MANAGER_ARG);
        Objects.requireNonNull(entityType, ENTITY_TYPE_ARG);
        Objects.requireNonNull(idType, "idType");
        Objects.requireNonNull(policy, POLICY_ARG);
        Objects.requireNonNull(owner, OWNER_ARG);
        final CriteriaBuilder builder = manager.getCriteriaBuilder();
        final CriteriaQuery<K> query = builder.createQuery(idType);
        final Root<E> root = query.from(entityType);
        final String idName = manager.getMetamodel().entity(entityType).getId(idType).getName();
        query.select(root.get(idName))
            .where(OwnershipSpecifications.predicate(root, builder, OwnershipScope.ownedOnly(owner), policy));

        return List.copyOf(manager.createQuery(query).getResultList());
    }

    private static <E> void detach(
        final EntityManager manager, final CriteriaBuilder builder, final Class<E> entityType,
        final OwnershipPolicy policy, final Object owner, final String property) {

        final CriteriaUpdate<E> update = builder.createCriteriaUpdate(entityType);
        final Root<E> root = update.from(entityType);

        update.set(property, (Object) null)
            .where(
                builder.and(OwnershipSpecifications.predicate(root, builder, OwnershipScope.ownedOnly(owner), policy),
                    builder.isNotNull(root.get(property))));
        manager.createQuery(update).executeUpdate();
    }
}
