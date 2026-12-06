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
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doReturn;

/**
 * Unit tests for {@link FilterSpecificationBuilder} verifying
 * empty-request handling, criterion-driven predicate dispatch,
 * and custom-specification composition.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({
    "unchecked", "rawtypes"
})
class FilterSpecificationBuilderTest {

    /** Sample property name used by tests. */
    private static final String NAME_FIELD = "name";

    /** Sample value used by EQ-class tests. */
    private static final String NAME_VALUE = "Acme";

    /** The synthetic search-vector property exposed for entities that opt into FTS. */
    private static final String SEARCH_VECTOR_FIELD = "searchVector";

    /** Sample search term passed to the {@code MATCHES} operator. */
    private static final String SEARCH_TERM = "rocket science";

    /** The JPA Criteria root used to resolve property paths. */
    @Mock
    private Root<Object> root;

    /** The JPA Criteria builder predicates dispatch to. */
    @Mock
    private CriteriaBuilder builder;

    /** The JPA Criteria query passed through specification.toPredicate(...). */
    @Mock
    private CriteriaQuery<?> query;

    /** A reusable raw {@code Path} mock returned by {@code root.get(...)}. */
    @Mock
    @SuppressWarnings("rawtypes")
    private Path path;

    private static Predicate mockPredicate() {

        return Mockito.mock(Predicate.class);
    }

    @Nested
    class EmptyRequest {

        @Test
        void shouldReturnNullPredicateWhenEmptyAndNoCustomSpec() {

            final FilterSpecificationBuilder<Object> sut = new FilterSpecificationBuilder<>();

            final Specification<Object> spec = sut.build(FilterRequest.empty());

            assertThat(spec.toPredicate(root, query, builder)).isNull();
        }

        @Test
        void shouldReturnCustomSpecWhenEmptyRequestComposedWithCustom() {

            final Predicate customPredicate = mockPredicate();
            final Specification<Object> custom = (root1, query1, builder1) -> customPredicate;
            final FilterSpecificationBuilder<Object> sut = new FilterSpecificationBuilder<>();

            final Specification<Object> spec = sut.build(FilterRequest.empty(), custom);

            assertThat(spec.toPredicate(root, query, builder)).isSameAs(customPredicate);
        }
    }

    @Nested
    class OperatorDispatch {

        @Test
        void shouldDispatchEqualToBuilderEqual() {

            doReturn(path).when(root).get(NAME_FIELD);
            final Specification<Object> spec = new FilterSpecificationBuilder<>()
                .build(FilterRequest.of(FilterCriterion.of(NAME_FIELD, Operator.EQ, NAME_VALUE)));

            spec.toPredicate(root, query, builder);

            then(builder).should().equal(path, NAME_VALUE);
        }

        @Test
        void shouldDispatchMatchesToFtsMatchesFunctionWrappedInIsTrue() {

            final Expression<String> literalExpr = Mockito.mock(Expression.class);
            final Expression<Boolean> ftsExpr = Mockito.mock(Expression.class);
            final Predicate truePredicate = mockPredicate();
            doReturn(path).when(root).get(SEARCH_VECTOR_FIELD);
            given(builder.literal(SEARCH_TERM)).willReturn(literalExpr);
            given(builder.function(FullTextSearchFunctionContributor.FTS_MATCHES, Boolean.class, path, literalExpr))
                .willReturn(ftsExpr);
            given(builder.isTrue(ftsExpr)).willReturn(truePredicate);

            final Specification<Object> spec = new FilterSpecificationBuilder<>()
                .build(FilterRequest.of(FilterCriterion.of(SEARCH_VECTOR_FIELD, Operator.MATCHES, SEARCH_TERM)));
            spec.toPredicate(root, query, builder);

            then(builder).should()
                .function(FullTextSearchFunctionContributor.FTS_MATCHES, Boolean.class, path, literalExpr);
            then(builder).should().isTrue(ftsExpr);
        }
    }

    @Nested
    class CriterionCountCap {

        @Test
        void shouldRejectFilterRequestExceedingMaxFilterCriteriaCap() {

            final int cap = FilterRuntimePropertiesHolder.current().maxFilterCriteria();
            final List<FilterCriterion> tooMany = new ArrayList<>(cap + 1);

            for (int idx = 0; idx <= cap; idx++) {

                tooMany.add(FilterCriterion.of(NAME_FIELD + idx, Operator.EQ, NAME_VALUE));
            }
            final Specification<Object> spec = new FilterSpecificationBuilder<>().build(FilterRequest.of(tooMany));

            assertThatThrownBy(() -> spec.toPredicate(root, query, builder)).isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("max-filter-criteria")
                .hasMessageContaining(String.valueOf(cap));
        }
    }

    @Nested
    class CustomSpecComposition {

        @Test
        void shouldComposeGeneratedAndCustomViaAnd() {

            doReturn(path).when(root).get(NAME_FIELD);
            final Predicate generatedPredicate = mockPredicate();
            given(builder.equal(path, NAME_VALUE)).willReturn(generatedPredicate);
            final Predicate aggregatedGenerated = mockPredicate();
            given(builder.and(generatedPredicate)).willReturn(aggregatedGenerated);
            final Predicate customPredicate = mockPredicate();
            final Specification<Object> custom = (root1, query1, builder1) -> customPredicate;
            final Predicate combined = mockPredicate();
            given(builder.and(aggregatedGenerated, customPredicate)).willReturn(combined);

            final Specification<Object> spec = new FilterSpecificationBuilder<>()
                .build(FilterRequest.of(FilterCriterion.of(NAME_FIELD, Operator.EQ, NAME_VALUE)), custom);

            assertThat(spec.toPredicate(root, query, builder)).isSameAs(combined);
        }
    }

    @Nested
    class SearchRankSort {

        @Test
        void shouldRewriteSearchRankSortToOrderByTsRankWhenMatchesPresent() {

            final Expression<String> matchesLiteral = Mockito.mock(Expression.class);
            final Expression<Boolean> ftsMatchesExpr = Mockito.mock(Expression.class);
            final Predicate truePredicate = mockPredicate();
            final Expression<String> rankLiteral = Mockito.mock(Expression.class);
            final Expression<Float> ftsRankExpr = Mockito.mock(Expression.class);
            final Order rankOrder = Mockito.mock(Order.class);
            doReturn(path).when(root).get(SEARCH_VECTOR_FIELD);
            given(builder.literal(SEARCH_TERM)).willReturn(matchesLiteral, rankLiteral);
            given(builder.function(FullTextSearchFunctionContributor.FTS_MATCHES, Boolean.class, path, matchesLiteral))
                .willReturn(ftsMatchesExpr);
            given(builder.isTrue(ftsMatchesExpr)).willReturn(truePredicate);
            given(builder.function(FullTextSearchFunctionContributor.FTS_RANK, Float.class, path, rankLiteral))
                .willReturn(ftsRankExpr);
            given(builder.desc(ftsRankExpr)).willReturn(rankOrder);
            doReturn(List.of()).when(query).getOrderList();

            final FilterRequest filter
                = FilterRequest.of(FilterCriterion.of(SEARCH_VECTOR_FIELD, Operator.MATCHES, SEARCH_TERM));
            final dev.daymor.ultimanexus.jvm.application.contract.pagination.Order<Object> order
                = dev.daymor.ultimanexus.jvm.application.contract.pagination.Order
                    .by(Sort.<Object>desc(FullTextSearchFunctionContributor.SEARCH_RANK_SORT_KEY));
            final Specification<Object> spec = new FilterSpecificationBuilder<>().build(filter, null, order);
            spec.toPredicate(root, query, builder);

            then(builder).should().desc(ftsRankExpr);
            then(query).should().orderBy(List.of(rankOrder));
        }

        @Test
        void shouldNotEmitOrderByWhenSearchRankPresentButNoMatchesCriterion() {

            final dev.daymor.ultimanexus.jvm.application.contract.pagination.Order<Object> order
                = dev.daymor.ultimanexus.jvm.application.contract.pagination.Order
                    .by(Sort.<Object>desc(FullTextSearchFunctionContributor.SEARCH_RANK_SORT_KEY));
            final Specification<Object> spec
                = new FilterSpecificationBuilder<>().build(FilterRequest.empty(), null, order);

            assertThat(spec.toPredicate(root, query, builder)).isNull();
            then(query).shouldHaveNoInteractions();
        }
    }

    @Nested
    class InvalidCriterionMapping {

        /** Reusable LIKE pattern used by the renderer-failure test. */
        private static final String LIKE_PATTERN = "%Acme%";

        /** Diagnostic message attached to the simulated renderer failure. */
        private static final String RENDERER_FAILURE_REASON = "bad pattern";

        @Test
        void shouldWrapIllegalArgumentExceptionFromRendererAsInvalidInputException() {

            doReturn(path).when(root).get(NAME_FIELD);
            given(builder.like(path, LIKE_PATTERN, '\\'))
                .willThrow(new IllegalArgumentException(RENDERER_FAILURE_REASON));

            final Specification<Object> spec = new FilterSpecificationBuilder<>()
                .build(FilterRequest.of(FilterCriterion.of(NAME_FIELD, Operator.LIKE, LIKE_PATTERN)));

            assertThatThrownBy(() -> spec.toPredicate(root, query, builder)).isInstanceOf(InvalidInputException.class)
                .hasMessageContaining(NAME_FIELD)
                .hasMessageContaining("LIKE")
                .hasMessageContaining(RENDERER_FAILURE_REASON)
                .hasCauseInstanceOf(IllegalArgumentException.class);
        }
    }
}
