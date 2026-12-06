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

import java.util.Collections;
import java.util.List;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

/**
 * Unit tests covering the {@code asInt} value-coercion error
 * branches inside {@link CriterionPredicateFactory}, reached via
 * {@code SIZE_*} operators on a collection-typed leaf.
 *
 * <p>
 * The helper accepts {@link Integer} directly and narrows other
 * {@link Number} subtypes via {@link Number#intValue()}; every other
 * input — {@code null} or any non-numeric value — must fail fast
 * with {@link IllegalArgumentException} so an invalid wire request
 * surfaces as an actionable {@code 400} instead of a downstream
 * JPA type error.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({
    "unchecked", "rawtypes"
})
class CriterionPredicateFactorySizeAsIntTest {

    /** Sample collection-typed leaf attribute name. */
    private static final String TAGS_FIELD = "tags";

    /** Outer criteria root walked by the dotted path. */
    @Mock
    private Root<Object> root;

    /** The JPA criteria builder predicates dispatch to. */
    @Mock
    private CriteriaBuilder builder;

    /** Path returned by {@code root.get("tags")} when the operator dispatch fires. */
    @Mock
    private Path tagsPath;

    @Test
    void shouldRejectNullValueWhenSizeOperatorReceivesNoOperand() {

        // Arrange
        doReturn(tagsPath).when(root).get(TAGS_FIELD);
        final List<@Nullable Object> values = Collections.singletonList(null);
        final FilterCriterion criterion = new FilterCriterion(TAGS_FIELD, Operator.SIZE_GT, values);

        // Act / Assert
        assertThatThrownBy(() -> CriterionPredicateFactory.render(criterion, root, builder))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("SIZE_* operator requires a non-null Integer value");
    }

    @Test
    void shouldRejectNonNumericValueWhenSizeOperatorReceivesIncompatibleType() {

        // Arrange
        doReturn(tagsPath).when(root).get(TAGS_FIELD);
        final FilterCriterion criterion = FilterCriterion.of(TAGS_FIELD, Operator.SIZE_GT, "not-an-int");

        // Act / Assert
        assertThatThrownBy(() -> CriterionPredicateFactory.render(criterion, root, builder))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("SIZE_* operator requires a numeric value")
            .hasMessageContaining(String.class.getName());
    }
}
