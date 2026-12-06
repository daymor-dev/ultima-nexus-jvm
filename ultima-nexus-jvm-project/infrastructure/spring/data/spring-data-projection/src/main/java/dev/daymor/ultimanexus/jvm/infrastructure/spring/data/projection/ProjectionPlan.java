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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.projection;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Immutable description of a projection's row shape and join graph,
 * passed to {@link ProjectionCriteriaSupport} to drive Criteria-API
 * query construction.
 *
 * <p>
 * Bundles the four pieces of metadata that always travel together:
 * the source entity class, the projection record class, the ordered
 * select expressions (one per record component), and the set of
 * singular relationships whose {@link jakarta.persistence.criteria.JoinType#LEFT}
 * joins the query must emit. Generated
 * {@code {Projection}RepositoryImpl} fragments build one
 * {@code ProjectionPlan} as a static field and reuse it across
 * every call.
 * </p>
 *
 * <p>
 * Each select expression follows the
 * {@code <alias>.<leaf>[.<leaf>...]} format produced by the
 * processor's projection-config resolver: the head segment is
 * either the entity-root alias ({@code "c"}) or one of the
 * declared singular relationship names; the remaining segments
 * walk through embeddables and scalar leaves.
 * </p>
 *
 * {@snippet :
 *
 * private static final ProjectionPlan<UUID, CompanyEntity, CompanySummary> PLAN
 *     = new ProjectionPlan<>(CompanyEntity.class, CompanySummary.class, List.of("c.id", "c.name"), Set.of());
 * }
 *
 * @param  rootClass         The source entity class.
 * @param  projectionClass   The projection record class.
 * @param  selectExpressions The ordered {@code <alias>.<leaf>}
 *                           expressions, one per record component;
 *                           defensively copied; iteration order
 *                           preserved.
 * @param  joinRelationships The set of singular relationship names
 *                           whose {@code LEFT JOIN}s the query must
 *                           emit; defensively copied; iteration
 *                           order preserved.
 * @param  <I>               The identifier type.
 * @param  <E>               The entity type.
 * @param  <P>               The projection record type.
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
public record ProjectionPlan<I extends Comparable<? super I> & Serializable, E extends Identifiable<
    I>, P extends Projection<E>>(
        Class<E> rootClass, Class<P> projectionClass, List<String> selectExpressions, Set<String> joinRelationships) {

    /**
     * Canonical constructor performing null validation and
     * defensively copying the collection components.
     */
    public ProjectionPlan {

        Objects.requireNonNull(rootClass, "rootClass");
        Objects.requireNonNull(projectionClass, "projectionClass");
        Objects.requireNonNull(selectExpressions, "selectExpressions");
        Objects.requireNonNull(joinRelationships, "joinRelationships");
        selectExpressions = Collections.unmodifiableList(new ArrayList<>(selectExpressions));
        joinRelationships = Collections.unmodifiableSet(new LinkedHashSet<>(joinRelationships));
    }
}
