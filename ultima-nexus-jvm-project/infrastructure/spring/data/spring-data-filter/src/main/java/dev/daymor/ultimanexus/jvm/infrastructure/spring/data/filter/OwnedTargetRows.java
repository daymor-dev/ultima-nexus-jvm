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
 * Answers whether a row an entity points at is one the caller may read, for a
 * to-one reference to an owned entity.
 *
 * <p>
 * A write names the row it references by identifier alone, so nothing in the
 * request proves the caller may see that row. The row is looked up by its
 * identifier inside the caller's read scope, with the same predicate that
 * narrows every read of the referenced entity: a row that is private to another
 * subject is indistinguishable from one that does not exist.
 * </p>
 *
 * {@snippet :
 *
 * boolean readable = OwnedTargetRows.readable(entityManager, PlaylistEntity.class, playlistId, scope, policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnedParentRows
 * @see    OwnershipSpecifications
 * @since  0.9.0
 */
public final class OwnedTargetRows {

    /** The identifier attribute every generated entity declares. */
    private static final String ID_ATTRIBUTE = "id";

    private OwnedTargetRows() {

        // Not instantiable
    }

    /**
     * Whether the referenced row exists within the rows the caller may read.
     *
     * @param  entityManager the entity manager of the referenced entity's persistence unit.
     * @param  targetType    the referenced entity's class.
     * @param  id            the identifier the write names.
     * @param  scope         the caller's scope on the referenced entity.
     * @param  policy        the referenced entity's own ownership declaration.
     * @return               {@code true} when the caller may read the row.
     */
    public static boolean readable(
        final EntityManager entityManager, final Class<?> targetType, final Object id, final OwnershipScope scope,
        final OwnershipPolicy policy) {

        Objects.requireNonNull(entityManager, "entityManager");
        Objects.requireNonNull(targetType, "targetType");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(policy, "policy");
        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaQuery<Long> query = builder.createQuery(Long.class);
        final Root<?> target = query.from(targetType);

        query.select(builder.count(target))
            .where(builder.equal(target.get(ID_ATTRIBUTE), id),
                OwnershipSpecifications.predicate(target, builder, scope, policy));

        return entityManager.createQuery(query).getSingleResult() > 0;
    }
}
