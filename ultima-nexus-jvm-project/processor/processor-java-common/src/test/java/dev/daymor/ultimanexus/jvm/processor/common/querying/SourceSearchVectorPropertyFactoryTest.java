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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral full-text search property factory.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceSearchVectorPropertyFactoryTest {

    /** The {@code @Schema} annotation FQN. */
    private static final String SCHEMA_FQN = "dev.daymor.ultimanexus.jvm.annotation.Schema";

    /** The {@code @Searchable} annotation FQN. */
    private static final String SEARCHABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Searchable";

    /** The entity's qualified name. */
    private static final String ARTICLE_FQN = "com.example.Article";

    /** The declared type of the probe's components. */
    private static final String STRING_TYPE = "java.lang.String";

    /** The searchable-list attribute. */
    private static final String SEARCHABLE_ATTR = "searchable";

    /** The component the probes mark searchable. */
    private static final String TITLE_FIELD = "title";

    private static FakeSourceType article(final FakeSourceProperty... properties) {

        return FakeSourceType.withProperties(ARTICLE_FQN, SourceShape.RECORD, List.of(properties), List.of());
    }

    private static List<QueryableProperty> register(final FakeSourceType type) {

        final List<QueryableProperty> sink = new ArrayList<>();
        SourceSearchVectorPropertyFactory.registerIfEnabled(type, sink, new LinkedHashSet<>());
        return sink;
    }

    @Test
    @DisplayName("Should register nothing when the entity asks for no full-text search")
    void shouldRegisterNothingWhenSearchNotRequested() {

        // Assert
        assertThat(register(article(FakeSourceProperty.of(TITLE_FIELD, STRING_TYPE)))).isEmpty();
    }

    @Test
    @DisplayName("Should register the search property from a central searchable list")
    void shouldRegisterFromCentralSearchableList() {

        // Arrange
        final FakeSourceType type = article(FakeSourceProperty.of(TITLE_FIELD, STRING_TYPE))
            .withAnnotation(FakeSourceAnnotation.of(SCHEMA_FQN).with(SEARCHABLE_ATTR, List.of(TITLE_FIELD)));

        // Assert
        assertThat(register(type)).singleElement()
            .satisfies(property -> assertThat(property.dottedPath())
                .isEqualTo(SourceSearchVectorPropertyFactory.SEARCH_VECTOR_PATH));
    }

    @Test
    @DisplayName("Should register nothing when the central searchable list is empty")
    void shouldRegisterNothingWhenSearchableListEmpty() {

        // Arrange
        final FakeSourceType type = article(FakeSourceProperty.of(TITLE_FIELD, STRING_TYPE))
            .withAnnotation(FakeSourceAnnotation.of(SCHEMA_FQN).with(SEARCHABLE_ATTR, List.of()));

        // Assert
        assertThat(register(type)).isEmpty();
    }

    @Test
    @DisplayName("Should register the search property from a field-level marker")
    void shouldRegisterFromFieldLevelMarker() {

        // Arrange
        final FakeSourceType type = article(
            FakeSourceProperty.of(TITLE_FIELD, STRING_TYPE).withAnnotation(FakeSourceAnnotation.of(SEARCHABLE_FQN)));

        // Assert
        assertThat(register(type)).hasSize(1);
    }

    @Test
    @DisplayName("Should register the search property only once for an already-seen path")
    void shouldRegisterOnlyOnceForSeenPath() {

        // Arrange
        final FakeSourceType type = article(
            FakeSourceProperty.of(TITLE_FIELD, STRING_TYPE).withAnnotation(FakeSourceAnnotation.of(SEARCHABLE_FQN)));
        final List<QueryableProperty> sink = new ArrayList<>();
        final Set<String> seen = new LinkedHashSet<>();
        seen.add(SourceSearchVectorPropertyFactory.SEARCH_VECTOR_PATH);

        // Act
        SourceSearchVectorPropertyFactory.registerIfEnabled(type, sink, seen);

        // Assert
        assertThat(sink).isEmpty();
    }
}
