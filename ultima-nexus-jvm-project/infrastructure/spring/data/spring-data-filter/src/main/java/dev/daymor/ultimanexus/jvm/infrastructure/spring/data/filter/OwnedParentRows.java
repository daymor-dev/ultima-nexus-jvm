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

import java.util.Objects;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Answers whether a parent row is one the caller may write, for an entity owned
 * through that parent.
 *
 * <p>
 * The parent is looked up by its identifier inside the caller's scope, with the
 * same predicate that narrows every read of it, so "may write" can never mean
 * more here than on the parent's own endpoints. A parent outside the scope is
 * indistinguishable from one that does not exist.
 * </p>
 *
 * {@snippet :
 *
 * boolean writable = OwnedParentRows.writable(entityManager, PlaylistEntity.class, playlistId, scope, policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipSpecifications
 * @since  0.9.0
 */
public final class OwnedParentRows {

    /** The identifier attribute every generated entity declares. */
    private static final String ID_ATTRIBUTE = "id";

    private OwnedParentRows() {

        // Not instantiable
    }

    /**
     * Whether the parent exists within the rows the caller may write.
     *
     * @param  entityManager the entity manager of the parent's persistence unit.
     * @param  parentType    the parent's entity class.
     * @param  parentId      the identifier the child names as its parent.
     * @param  scope         the caller's scope on the parent; only its writable
     *                       part is consulted.
     * @param  policy        the policy governing the child, which carries the
     *                       parent's own declaration.
     * @return               {@code true} when the caller may write the parent.
     */
    public static boolean writable(
        final EntityManager entityManager, final Class<?> parentType, final Object parentId, final OwnershipScope scope,
        final OwnershipPolicy policy) {

        Objects.requireNonNull(entityManager, "entityManager");
        Objects.requireNonNull(parentType, "parentType");
        Objects.requireNonNull(parentId, "parentId");
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(policy, "policy");
        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaQuery<Long> query = builder.createQuery(Long.class);
        final Root<?> parent = query.from(parentType);

        query.select(builder.count(parent))
            .where(builder.equal(parent.get(ID_ATTRIBUTE), parentId),
                OwnershipSpecifications.predicate(parent, builder, scope.writable(), policy.parentView()));

        return entityManager.createQuery(query).getSingleResult() > 0;
    }
}
