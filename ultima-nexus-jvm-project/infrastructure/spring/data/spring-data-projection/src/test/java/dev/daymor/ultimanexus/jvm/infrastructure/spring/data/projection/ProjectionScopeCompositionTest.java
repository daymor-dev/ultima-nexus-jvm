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

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the composition of a request filter with the scope a caller may read, which narrows the page, the
 * total and the cursor pages of a named projection.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProjectionScopeCompositionTest {

    /** The name the filter answers to. */
    private static final String FILTER = "filter";

    /** The name the scope answers to. */
    private static final String SCOPE = "scope";

    @Test
    void shouldLeaveTheFilterAloneWhenThereIsNoScope() {

        final Specification<Object> filter = (root, query, builder) -> null;

        assertThat(ProjectionCriteriaSupport.within(filter, null)).isSameAs(filter);
    }

    @Test
    void shouldReadWithTheScopeAloneWhenThereIsNoFilter() {

        final Specification<Object> scope = (root, query, builder) -> null;

        assertThat(ProjectionCriteriaSupport.within(null, scope)).isSameAs(scope);
    }

    @Test
    void shouldReadWithNothingWhenNeitherIsPresent() {

        assertThat(ProjectionCriteriaSupport.<Object>within(null, null)).isNull();
    }

    @Test
    void shouldConsultBothTheFilterAndTheScopeWhenBothArePresent() {

        final List<String> consulted = new ArrayList<>();
        final Specification<Object> filter = (root, query, builder) -> {

            consulted.add(FILTER);
            return null;
        };
        final Specification<Object> scope = (root, query, builder) -> {

            consulted.add(SCOPE);
            return null;
        };

        final Specification<Object> joined = ProjectionCriteriaSupport.within(filter, scope);
        assertThat(joined).isNotNull();
        joined.toPredicate(inert(Root.class), inert(CriteriaQuery.class), inert(CriteriaBuilder.class));

        assertThat(consulted).containsExactlyInAnyOrder(FILTER, SCOPE);
    }

    @SuppressWarnings("unchecked")
    private static <T> T inert(final Class<?> type) {

        return (T) Proxy.newProxyInstance(Thread.currentThread().getContextClassLoader(), new Class<?>[] {
            type
        }, (self, method, args) -> null);
    }
}
