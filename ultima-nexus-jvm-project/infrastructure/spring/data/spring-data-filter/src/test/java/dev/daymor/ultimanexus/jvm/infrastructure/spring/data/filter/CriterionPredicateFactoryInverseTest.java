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
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doReturn;

/**
 * Unit tests for the inverse-relationship rendering branch of
 * {@link CriterionPredicateFactory}: when a criterion's first
 * dotted-path segment is registered in an
 * {@link InverseRelationshipRegistry}, the renderer must compile
 * the criterion to an {@code EXISTS} subquery rooted at the
 * registered owning-side entity, correlated via the registered
 * field.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({
    "unchecked", "rawtypes"
})
class CriterionPredicateFactoryInverseTest {

    /** Inverse path name registered on the target entity. */
    private static final String TASKS_PATH = "tasks";

    /** Owner-side relationship field on the owner entity correlating back to the target. */
    private static final String PROJECT_FIELD = "project";

    /** Sample id leaf inside the inverse subquery. */
    private static final String ID_LEAF = "id";

    /** Sample scalar leaf reachable via {@code @Filter(inverseTraversable = true)}. */
    private static final String TITLE_LEAF = "title";

    /** Sample full inverse-id criterion path. */
    private static final String TASKS_ID_PATH = "tasks.id";

    /** Sample full inverse-traversed scalar criterion path. */
    private static final String TASKS_TITLE_PATH = "tasks.title";

    /** Sample title literal value. */
    private static final String TITLE_VALUE = "Refactor";

    /** Forward (non-inverse) scalar field name used by the registry-fallthrough case. */
    private static final String FORWARD_NAME_FIELD = "name";

    /** Forward-field literal value used by the registry-fallthrough case. */
    private static final String FORWARD_NAME_VALUE = "Acme";

    /** Sample owning-side entity class registered against the {@code tasks} inverse. */
    private static final Class<?> OWNER_ENTITY_CLASS = OwnerStub.class;

    /** Outer criteria root the subquery correlates to. */
    @Mock
    private Root<Object> root;

    /** The JPA Criteria builder predicates dispatch to. */
    @Mock
    private CriteriaBuilder builder;

    /** The enclosing query the subquery is attached to. */
    @Mock
    private CriteriaQuery<?> query;

    /** The subquery the renderer opens for the EXISTS clause. */
    @Mock
    private Subquery subquery;

    /** Owner-rooted subquery root (not the outer root). */
    @Mock
    private Root ownerRoot;

    /** Correlation path: {@code ownerRoot.get("project")}. */
    @Mock
    private Path correlationPath;

    /** Leaf path inside the subquery (e.g. {@code ownerRoot.get("id")}). */
    @Mock
    private Path leafPath;

    /** Leaf predicate returned by the operator renderer. */
    @Mock
    private Predicate leafPredicate;

    /** Correlation predicate equating {@code ownerRoot.get("project")} with the outer root. */
    @Mock
    private Predicate correlationPredicate;

    /** Conjunction of the correlation predicate and the leaf predicate. */
    @Mock
    private Predicate combinedPredicate;

    /** Literal expression returned by {@code builder.literal(1L)}. */
    @Mock
    private Expression literalExpr;

    /** Predicate the EXISTS branch composes around the subquery. */
    @Mock
    private Predicate existsPredicate;

    @Test
    void shouldOpenExistsSubqueryRootedAtOwnerWhenPathIsRegisteredInverse() {

        givenInverseSubqueryWiring();
        doReturn(leafPath).when(ownerRoot).get(ID_LEAF);
        final UUID id = UUID.randomUUID();
        given(builder.equal(leafPath, id)).willReturn(leafPredicate);

        final FilterCriterion criterion = FilterCriterion.of(TASKS_ID_PATH, Operator.EQ, id);
        final Predicate result = CriterionPredicateFactory.render(criterion, root, query, builder, registry());

        assertThat(result).isSameAs(existsPredicate);
        then(subquery).should().select(literalExpr);
        then(subquery).should().where(combinedPredicate);
        then(builder).should().exists(subquery);
    }

    @Test
    void shouldUseInRendererInsideExistsSubqueryWhenInverseOperatorIsIn() {

        givenInverseSubqueryWiring();
        doReturn(leafPath).when(ownerRoot).get(ID_LEAF);
        final List<Object> ids = List.of(UUID.randomUUID(), UUID.randomUUID());
        given(leafPath.in(ids)).willReturn(leafPredicate);

        final FilterCriterion criterion = FilterCriterion.in(TASKS_ID_PATH, Operator.IN, ids);
        final Predicate result = CriterionPredicateFactory.render(criterion, root, query, builder, registry());

        assertThat(result).isSameAs(existsPredicate);
        then(leafPath).should().in(ids);
    }

    @Test
    void shouldUseNotEqualRendererInsideExistsSubqueryWhenInverseOperatorIsNeq() {

        givenInverseSubqueryWiring();
        doReturn(leafPath).when(ownerRoot).get(ID_LEAF);
        final UUID id = UUID.randomUUID();
        given(builder.notEqual(leafPath, id)).willReturn(leafPredicate);

        final FilterCriterion criterion = FilterCriterion.of(TASKS_ID_PATH, Operator.NEQ, id);
        final Predicate result = CriterionPredicateFactory.render(criterion, root, query, builder, registry());

        assertThat(result).isSameAs(existsPredicate);
        then(builder).should().notEqual(leafPath, id);
    }

    @Test
    void shouldRouteDeeperScalarLeafThroughInverseSubqueryWhenPathHasMultipleSegments() {

        givenInverseSubqueryWiring();
        doReturn(leafPath).when(ownerRoot).get(TITLE_LEAF);
        given(builder.equal(leafPath, TITLE_VALUE)).willReturn(leafPredicate);

        final FilterCriterion criterion = FilterCriterion.of(TASKS_TITLE_PATH, Operator.EQ, TITLE_VALUE);
        final Predicate result = CriterionPredicateFactory.render(criterion, root, query, builder, registry());

        assertThat(result).isSameAs(existsPredicate);
        then(builder).should().equal(leafPath, TITLE_VALUE);
    }

    @Test
    void shouldFallThroughToForwardPathWhenRegistryIsEmpty() {

        doReturn(leafPath).when(root).get(FORWARD_NAME_FIELD);
        given(builder.equal(leafPath, FORWARD_NAME_VALUE)).willReturn(leafPredicate);

        final FilterCriterion criterion = FilterCriterion.of(FORWARD_NAME_FIELD, Operator.EQ, FORWARD_NAME_VALUE);
        final Predicate result
            = CriterionPredicateFactory.render(criterion, root, query, builder, InverseRelationshipRegistry.empty());

        assertThat(result).isSameAs(leafPredicate);
        then(builder).should().equal(leafPath, FORWARD_NAME_VALUE);
    }

    @Test
    void shouldFailWithIllegalStateWhenInverseRequiresQueryButNoneIsAvailable() {

        final FilterCriterion criterion = FilterCriterion.of(TASKS_ID_PATH, Operator.EQ, UUID.randomUUID());

        assertThatThrownBy(() -> CriterionPredicateFactory.render(criterion, root, null, builder, registry()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(TASKS_ID_PATH)
            .hasMessageContaining(TASKS_PATH);
    }

    private void givenInverseSubqueryWiring() {

        doReturn(subquery).when(query).subquery(Long.class);
        doReturn(ownerRoot).when(subquery).from(OWNER_ENTITY_CLASS);
        doReturn(correlationPath).when(ownerRoot).get(PROJECT_FIELD);
        given(builder.equal(correlationPath, root)).willReturn(correlationPredicate);
        given(builder.and(correlationPredicate, leafPredicate)).willReturn(combinedPredicate);
        given(builder.literal(1L)).willReturn(literalExpr);
        given(subquery.select(literalExpr)).willReturn(subquery);
        given(subquery.where(combinedPredicate)).willReturn(subquery);
        given(builder.exists(subquery)).willReturn(existsPredicate);
    }

    private static InverseRelationshipRegistry registry() {

        return new InverseRelationshipRegistry(
            Map.of(TASKS_PATH, new InverseRelationshipRegistry.Registration(OWNER_ENTITY_CLASS, PROJECT_FIELD)));
    }

    /** Marker type used as the registered owning-side entity class in tests. */
    private interface OwnerStub {

        // Marker type; no members.
    }
}
