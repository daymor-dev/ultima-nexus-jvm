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

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.persistence.metamodel.Bindable;
import jakarta.persistence.metamodel.PluralAttribute;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doReturn;

/**
 * Unit tests for {@link CriterionPredicateFactory} verifying the
 * EXISTS-subquery branch when a criterion's dotted path crosses a
 * plural attribute (collection-element traversal opted in via
 * {@code @Filter(traversable = true)}).
 *
 * <p>
 * Scalar-path render branches are exercised indirectly by
 * {@link FilterSpecificationBuilderTest}; this class focuses on the
 * subquery routing introduced by Sub-block A.6.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({
    "unchecked", "rawtypes"
})
class CriterionPredicateFactoryTest {

    /** Sample collection-typed property name. */
    private static final String TAGS_FIELD = "tags";

    /** Sample collection-element leaf attribute. */
    private static final String LABEL_LEAF = "label";

    /** Dotted path that crosses the {@code tags} plural attribute. */
    private static final String TAGS_LABEL_PATH = "tags.label";

    /** Sample value the EQ branch dispatches to {@code builder.equal(...)}. */
    private static final String PREMIUM_VALUE = "premium";

    /** Outer criteria root the subquery correlates to. */
    @Mock
    private Root<Object> root;

    /** The JPA Criteria builder predicates dispatch to. */
    @Mock
    private CriteriaBuilder builder;

    /** The enclosing query the subquery is attached to. */
    @Mock
    private CriteriaQuery<?> query;

    /** Collection-typed path returned by {@code root.get("tags")}. */
    @Mock
    private Path tagsPath;

    /** Plural-attribute model carried by {@link #tagsPath}. */
    @Mock
    private PluralAttribute tagsModel;

    /** The subquery the renderer opens for the EXISTS clause. */
    @Mock
    private Subquery subquery;

    /** Subquery root created via {@code subquery.from(rootEntityType)}. */
    @Mock
    private Root subRoot;

    /** Per-element join inside the subquery. */
    @Mock
    private Join elementFrom;

    /** Correlation predicate joining the subquery root to the outer root. */
    @Mock
    private Predicate correlationPredicate;

    /** Conjunction of the correlation predicate and the leaf predicate. */
    @Mock
    private Predicate combinedPredicate;

    /** Leaf path inside the subquery (the collection element's leaf attribute). */
    @Mock
    private Path leafPath;

    /** Literal expression returned by {@code builder.literal(1L)}. */
    @Mock
    private Expression literalExpr;

    /** Predicate the EXISTS branch composes around the subquery. */
    @Mock
    private Predicate existsPredicate;

    /** Leaf predicate returned by {@code builder.equal(...)}. */
    @Mock
    private Predicate leafPredicate;

    @Test
    void shouldOpenExistsSubqueryWhenPathCrossesPluralAttribute() {

        givenPluralTagsCollectionDetected();
        doReturn(Object.class).when(root).getJavaType();
        doReturn(subquery).when(query).subquery(Long.class);
        doReturn(subRoot).when(subquery).from(Object.class);
        doReturn(elementFrom).when(subRoot).join(TAGS_FIELD);
        doReturn(leafPath).when(elementFrom).get(LABEL_LEAF);
        given(builder.equal(leafPath, PREMIUM_VALUE)).willReturn(leafPredicate);
        given(builder.equal(subRoot, root)).willReturn(correlationPredicate);
        given(builder.and(correlationPredicate, leafPredicate)).willReturn(combinedPredicate);
        given(builder.literal(1L)).willReturn(literalExpr);
        given(subquery.select(literalExpr)).willReturn(subquery);
        given(subquery.where(combinedPredicate)).willReturn(subquery);
        given(builder.exists(subquery)).willReturn(existsPredicate);

        final FilterCriterion criterion = FilterCriterion.of(TAGS_LABEL_PATH, Operator.EQ, PREMIUM_VALUE);
        final Predicate result = CriterionPredicateFactory.render(criterion, root, query, builder);

        assertThat(result).isSameAs(existsPredicate);
        then(subquery).should().select(literalExpr);
        then(subquery).should().where(combinedPredicate);
        then(builder).should().exists(subquery);
    }

    @Test
    void shouldFailWhenSubqueryIsRequiredButQueryParamIsNull() {

        givenPluralTagsCollectionDetected();

        final FilterCriterion criterion = FilterCriterion.of(TAGS_LABEL_PATH, Operator.EQ, PREMIUM_VALUE);

        assertThatThrownBy(() -> CriterionPredicateFactory.render(criterion, root, null, builder))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(TAGS_LABEL_PATH)
            .hasMessageContaining("collection boundary");
    }

    @Test
    void shouldRejectInOperatorExceedingMaxInClauseCap() {

        final int cap = FilterRuntimePropertiesHolder.current().maxInClauseSize();
        final List<Object> tooMany = new ArrayList<>(cap + 1);

        for (int idx = 0; idx <= cap; idx++) {

            tooMany.add("value-" + idx);
        }
        final FilterCriterion criterion = new FilterCriterion(LABEL_LEAF, Operator.IN, tooMany);

        assertThatThrownBy(() -> CriterionPredicateFactory.render(criterion, root, query, builder))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("max-in-clause-size")
            .hasMessageContaining(String.valueOf(cap));
    }

    private void givenPluralTagsCollectionDetected() {

        doReturn(tagsPath).when(root).get(TAGS_FIELD);
        given(tagsPath.getModel()).willReturn(tagsModel);
        given(tagsModel.getBindableType()).willReturn(Bindable.BindableType.PLURAL_ATTRIBUTE);
    }
}
