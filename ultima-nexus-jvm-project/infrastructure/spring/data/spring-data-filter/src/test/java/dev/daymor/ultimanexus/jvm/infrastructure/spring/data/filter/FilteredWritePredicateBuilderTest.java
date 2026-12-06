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

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.metamodel.Bindable;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doReturn;

/**
 * Unit tests for {@link FilteredWritePredicateBuilder} verifying
 * empty-request handling, scalar-criterion conjunction /
 * disjunction, and rejection of collection-path criteria on the
 * single-statement write path.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({
    "unchecked", "rawtypes"
})
class FilteredWritePredicateBuilderTest {

    /** Sample scalar property name. */
    private static final String STATUS_FIELD = "status";

    /** Sample scalar property value. */
    private static final String STATUS_VALUE = "PENDING";

    /** A second scalar property name for the disjunction test. */
    private static final String NAME_FIELD = "name";

    /** A second scalar property value for the disjunction test. */
    private static final String NAME_VALUE = "Acme";

    /** A collection-crossing dotted path the single-statement write rejects. */
    private static final String COLLECTION_PATH = "tasks.name";

    /** The {@code CriteriaUpdate} / {@code CriteriaDelete} root. */
    @Mock
    private Root<Object> root;

    /** The JPA criteria builder predicates dispatch to. */
    @Mock
    private CriteriaBuilder builder;

    /** A reusable raw {@code Path} mock returned by {@code root.get(...)}. */
    @Mock
    @SuppressWarnings("rawtypes")
    private Path path;

    private static Predicate mockPredicate() {

        return Mockito.mock(Predicate.class);
    }

    @Test
    void shouldReturnNullWhenFilterEmpty() {

        assertThat(FilteredWritePredicateBuilder.build(FilterRequest.empty(), root, builder)).isNull();
    }

    @Test
    void shouldConjoinScalarCriteriaWhenCombineWithAnd() {

        final Predicate rendered = mockPredicate();
        final Predicate combined = mockPredicate();
        doReturn(path).when(root).get(STATUS_FIELD);
        given(builder.equal(path, STATUS_VALUE)).willReturn(rendered);
        given(builder.and(List.of(rendered))).willReturn(combined);

        final Predicate result = FilteredWritePredicateBuilder
            .build(FilterRequest.of(FilterCriterion.of(STATUS_FIELD, Operator.EQ, STATUS_VALUE)), root, builder);

        assertThat(result).isSameAs(combined);
    }

    @Test
    void shouldDisjoinScalarCriteriaWhenCombineWithOr() {

        final Predicate first = mockPredicate();
        final Predicate second = mockPredicate();
        final Predicate combined = mockPredicate();
        doReturn(path).when(root).get(STATUS_FIELD);
        doReturn(path).when(root).get(NAME_FIELD);
        given(builder.equal(path, STATUS_VALUE)).willReturn(first);
        given(builder.equal(path, NAME_VALUE)).willReturn(second);
        given(builder.or(List.of(first, second))).willReturn(combined);

        final FilterRequest filter = FilterRequest.any(FilterCriterion.of(STATUS_FIELD, Operator.EQ, STATUS_VALUE),
            FilterCriterion.of(NAME_FIELD, Operator.EQ, NAME_VALUE));
        final Predicate result = FilteredWritePredicateBuilder.build(filter, root, builder);

        assertThat(result).isSameAs(combined);
    }

    @Test
    void shouldRejectCollectionPathCriterion() {

        final Bindable pluralModel = Mockito.mock(Bindable.class);
        doReturn(path).when(root).get("tasks");
        doReturn(pluralModel).when(path).getModel();
        given(pluralModel.getBindableType()).willReturn(Bindable.BindableType.PLURAL_ATTRIBUTE);

        assertThatThrownBy(() -> FilteredWritePredicateBuilder
            .build(FilterRequest.of(FilterCriterion.of(COLLECTION_PATH, Operator.EQ, "x")), root, builder))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(COLLECTION_PATH);
    }
}
