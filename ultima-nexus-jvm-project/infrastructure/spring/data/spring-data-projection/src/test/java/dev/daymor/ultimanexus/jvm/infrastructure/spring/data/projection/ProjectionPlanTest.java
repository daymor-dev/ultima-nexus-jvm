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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProjectionPlan}: canonical-constructor null
 * rejection, defensive copying of both collection components, the
 * insertion-order preservation contract that downstream Criteria
 * builders depend on, and the unmodifiable-view enforcement on the
 * exposed collections.
 *
 * <p>
 * Would regress if the canonical constructor ever swapped its
 * order-preserving copy idiom for {@code List.copyOf} /
 * {@code Set.copyOf} — both of those JDK forms strip iteration order
 * for sets and would silently change generated-query column order
 * across JDK releases.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProjectionPlanTest {

    /** First select expression used in successful-construction tests. */
    private static final String SELECT_ID = "c.id";

    /** Second select expression used in successful-construction tests. */
    private static final String SELECT_NAME = "c.name";

    /** Third select expression used in order-sensitive tests. */
    private static final String SELECT_ADDRESS = "c.address.city";

    /** Sample join relationship name. */
    private static final String JOIN_ADDRESS = "address";

    /** Second sample join relationship name. */
    private static final String JOIN_OWNER = "owner";

    @Test
    void shouldThrowNullPointerExceptionWhenRootClassIsNull() {

        assertThatNullPointerException()
            .isThrownBy(() -> planOf(null, SampleProjection.class, List.of(SELECT_ID), Set.<String>of()))
            .withMessage("rootClass");
    }

    @Test
    void shouldThrowNullPointerExceptionWhenProjectionClassIsNull() {

        assertThatNullPointerException()
            .isThrownBy(() -> planOf(entityClass(), null, List.of(SELECT_ID), Set.<String>of()))
            .withMessage("projectionClass");
    }

    @Test
    void shouldThrowNullPointerExceptionWhenSelectExpressionsIsNull() {

        assertThatNullPointerException()
            .isThrownBy(() -> planOf(entityClass(), SampleProjection.class, null, Set.<String>of()))
            .withMessage("selectExpressions");
    }

    @Test
    void shouldThrowNullPointerExceptionWhenJoinRelationshipsIsNull() {

        assertThatNullPointerException()
            .isThrownBy(() -> planOf(entityClass(), SampleProjection.class, List.of(SELECT_ID), null))
            .withMessage("joinRelationships");
    }

    @Test
    void shouldDefensivelyCopySelectExpressionsAtConstruction() {

        final List<String> mutable = new ArrayList<>();
        mutable.add(SELECT_ID);

        final ProjectionPlan<UUID, TestIdentifiable<UUID>, SampleProjection> plan
            = planOf(entityClass(), SampleProjection.class, mutable, Set.<String>of());
        mutable.add(SELECT_NAME);

        assertThat(plan.selectExpressions()).containsExactly(SELECT_ID);
    }

    @Test
    void shouldDefensivelyCopyJoinRelationshipsAtConstruction() {

        final Set<String> mutable = new LinkedHashSet<>();
        mutable.add(JOIN_ADDRESS);

        final ProjectionPlan<UUID, TestIdentifiable<UUID>, SampleProjection> plan
            = planOf(entityClass(), SampleProjection.class, List.of(SELECT_ID), mutable);
        mutable.add(JOIN_OWNER);

        assertThat(plan.joinRelationships()).containsExactly(JOIN_ADDRESS);
    }

    @Test
    void shouldPreserveInsertionOrderOfSelectExpressions() {

        final ProjectionPlan<UUID, TestIdentifiable<UUID>, SampleProjection> plan = planOf(entityClass(),
            SampleProjection.class, List.of(SELECT_ID, SELECT_NAME, SELECT_ADDRESS), Set.<String>of());

        assertThat(plan.selectExpressions()).containsExactly(SELECT_ID, SELECT_NAME, SELECT_ADDRESS);
    }

    @Test
    void shouldPreserveInsertionOrderOfJoinRelationships() {

        final Set<String> source = new LinkedHashSet<>();
        source.add(JOIN_ADDRESS);
        source.add(JOIN_OWNER);

        final ProjectionPlan<UUID, TestIdentifiable<UUID>, SampleProjection> plan
            = planOf(entityClass(), SampleProjection.class, List.of(SELECT_ID), source);

        assertThat(plan.joinRelationships()).containsExactly(JOIN_ADDRESS, JOIN_OWNER);
    }

    @Test
    void shouldRejectMutationOfReturnedSelectExpressions() {

        final ProjectionPlan<UUID, TestIdentifiable<UUID>, SampleProjection> plan
            = planOf(entityClass(), SampleProjection.class, List.of(SELECT_ID), Set.<String>of());

        assertThatThrownBy(() -> plan.selectExpressions().add(SELECT_NAME))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectMutationOfReturnedJoinRelationships() {

        final ProjectionPlan<UUID, TestIdentifiable<UUID>, SampleProjection> plan
            = planOf(entityClass(), SampleProjection.class, List.of(SELECT_ID), Set.<String>of(JOIN_ADDRESS));

        assertThatThrownBy(() -> plan.joinRelationships().add(JOIN_OWNER))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    private static ProjectionPlan<UUID, TestIdentifiable<UUID>, SampleProjection> planOf(
        final Class<TestIdentifiable<UUID>> rootClass, final Class<SampleProjection> projectionClass,
        final List<String> selectExpressions, final Set<String> joinRelationships) {

        return ProjectionPlanTest.<UUID, TestIdentifiable<UUID>, SampleProjection>newPlan(rootClass, projectionClass,
            selectExpressions, joinRelationships);
    }

    /**
     * Builds a plan through a generic method whose type arguments the caller spells out: PMD 7.28.0 throws a
     * {@code ConcurrentModificationException} while inferring the type arguments of a {@code ProjectionPlan}
     * constructor call whose parameters are fixed only by the arguments, with or without a diamond. See
     * check-plugins.adoc, 'Known issue: ConcurrentModificationException in type inference'.
     *
     * @param  <I>               the identifier type.
     * @param  <E>               the root entity type.
     * @param  <P>               the projection type.
     * @param  rootClass         the root entity class.
     * @param  projectionClass   the projection class.
     * @param  selectExpressions the select expressions.
     * @param  joinRelationships the join relationships.
     * @return                   the plan.
     */
    private static <
        I extends Comparable<? super I> & Serializable, E extends Identifiable<I>, P extends Projection<E>>
        ProjectionPlan<I, E, P> newPlan(
            final Class<E> rootClass, final Class<P> projectionClass, final List<String> selectExpressions,
            final Set<String> joinRelationships) {

        return new ProjectionPlan<>(rootClass, projectionClass, selectExpressions, joinRelationships);
    }

    @SuppressWarnings("unchecked")
    private static Class<TestIdentifiable<UUID>> entityClass() {

        return (Class<TestIdentifiable<UUID>>) (Class<?>) TestIdentifiable.class;
    }

    /**
     * Minimal in-test projection stub used as the
     * {@code projectionClass} type parameter.
     *
     * @param id   The identifier component.
     * @param name The name component.
     */
    private record SampleProjection(UUID id, String name) implements Projection<TestIdentifiable<UUID>> {}
}
