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

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.application.contract.filter.path.FilterPredicate;
import dev.daymor.ultimanexus.jvm.application.contract.filter.path.FilterPredicates;
import dev.daymor.ultimanexus.jvm.application.contract.filter.path.ScalarPath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doReturn;

/**
 * Unit tests for {@link Specifications#from(FilterPredicate)} —
 * verifies leaf rendering through
 * {@link CriterionPredicateFactory} and composite combination via
 * {@code cb.and / or / not}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({
    "unchecked", "rawtypes", "PMD.UnnecessaryVarargsArrayCreation"
})
class SpecificationsTest {

    /** Sample property for the leaf predicates. */
    private static final String NAME_FIELD = "name";

    /** Second sample property used for composites. */
    private static final String STATUS_FIELD = "status";

    /** Sample value passed to the {@code EQ} operator. */
    private static final String NAME_VALUE = "Acme";

    /** Sample value passed to the second {@code EQ} operator. */
    private static final String STATUS_VALUE = "ACTIVE";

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

    @Test
    void shouldRenderLeafThroughCriterionPredicateFactory() {

        final Predicate eqPredicate = Mockito.mock(Predicate.class);
        doReturn(path).when(root).get(NAME_FIELD);
        given(builder.equal(path, NAME_VALUE)).willReturn(eqPredicate);

        final Specification<Object> spec = Specifications.from(ScalarPath.<String>of(NAME_FIELD).eq(NAME_VALUE));
        final Predicate result = spec.toPredicate(root, query, builder);

        assertThat(result).isSameAs(eqPredicate);
    }

    @Test
    void shouldCombineAndCompositeViaBuilderAnd() {

        final Predicate eqA = Mockito.mock(Predicate.class);
        final Predicate eqB = Mockito.mock(Predicate.class);
        final Predicate combined = Mockito.mock(Predicate.class);
        final Path pathA = Mockito.mock(Path.class);
        final Path pathB = Mockito.mock(Path.class);
        doReturn(pathA).when(root).get(NAME_FIELD);
        doReturn(pathB).when(root).get(STATUS_FIELD);
        given(builder.equal(pathA, NAME_VALUE)).willReturn(eqA);
        given(builder.equal(pathB, STATUS_VALUE)).willReturn(eqB);
        given(builder.and(new Predicate[] {
            eqA, eqB
        })).willReturn(combined);

        final FilterPredicate predicate = FilterPredicates.and(ScalarPath.<String>of(NAME_FIELD).eq(NAME_VALUE),
            ScalarPath.<String>of(STATUS_FIELD).eq(STATUS_VALUE));

        final Predicate result = Specifications.<Object>from(predicate).toPredicate(root, query, builder);

        assertThat(result).isSameAs(combined);
    }

    @Test
    void shouldCombineOrCompositeViaBuilderOr() {

        final Predicate eqA = Mockito.mock(Predicate.class);
        final Predicate eqB = Mockito.mock(Predicate.class);
        final Predicate combined = Mockito.mock(Predicate.class);
        final Path pathA = Mockito.mock(Path.class);
        final Path pathB = Mockito.mock(Path.class);
        doReturn(pathA).when(root).get(NAME_FIELD);
        doReturn(pathB).when(root).get(STATUS_FIELD);
        given(builder.equal(pathA, NAME_VALUE)).willReturn(eqA);
        given(builder.equal(pathB, STATUS_VALUE)).willReturn(eqB);
        given(builder.or(new Predicate[] {
            eqA, eqB
        })).willReturn(combined);

        final FilterPredicate predicate = FilterPredicates.or(ScalarPath.<String>of(NAME_FIELD).eq(NAME_VALUE),
            ScalarPath.<String>of(STATUS_FIELD).eq(STATUS_VALUE));

        final Predicate result = Specifications.<Object>from(predicate).toPredicate(root, query, builder);

        assertThat(result).isSameAs(combined);
    }

    @Test
    void shouldNegateNotCompositeViaBuilderNot() {

        final Predicate inner = Mockito.mock(Predicate.class);
        final Predicate negated = Mockito.mock(Predicate.class);
        doReturn(path).when(root).get(NAME_FIELD);
        given(builder.equal(path, NAME_VALUE)).willReturn(inner);
        given(builder.not(inner)).willReturn(negated);

        final FilterPredicate predicate = FilterPredicates.not(ScalarPath.<String>of(NAME_FIELD).eq(NAME_VALUE));

        final Predicate result = Specifications.<Object>from(predicate).toPredicate(root, query, builder);

        assertThat(result).isSameAs(negated);
        then(builder).should().not(inner);
    }
}
