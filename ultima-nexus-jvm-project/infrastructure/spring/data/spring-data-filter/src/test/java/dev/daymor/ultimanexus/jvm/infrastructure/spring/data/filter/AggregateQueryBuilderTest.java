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

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for the empty-aggregate guard on
 * {@link AggregateQueryBuilder#execute}.
 *
 * <p>
 * The builder must short-circuit with
 * {@link InvalidInputException} before touching the
 * {@link EntityManager} when the caller hands in an
 * {@link AggregateRequest#isEmpty()} request — there is no
 * meaningful aggregation without at least one projection. The test
 * verifies both the exception and the no-touch contract so a
 * regression introducing the criteria query before the guard would
 * surface immediately.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class AggregateQueryBuilderTest {

    /** Mock entity manager that must remain untouched on the empty-aggregate path. */
    @Mock
    private EntityManager entityManager;

    @Test
    void shouldRejectEmptyAggregateRequestBeforeTouchingEntityManager() {

        // Arrange
        final AggregateQueryBuilder<Object> builder = new AggregateQueryBuilder<>(entityManager, Object.class);
        final AggregateRequest empty = AggregateRequest.empty();
        final FilterRequest filter = FilterRequest.empty();

        // Act / Assert
        assertThatThrownBy(() -> builder.execute(empty, filter, null)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("aggregate request must define at least one projection");
        then(entityManager).shouldHaveNoInteractions();
    }
}
