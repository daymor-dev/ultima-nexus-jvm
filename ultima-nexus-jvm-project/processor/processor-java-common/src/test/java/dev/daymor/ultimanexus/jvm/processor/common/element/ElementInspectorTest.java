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

package dev.daymor.ultimanexus.jvm.processor.common.element;

import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ElementInspector}, covering detection of declarations
 * a generator already produced.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ElementInspectorTest {

    /** The declaration the neutral generated-marker cases are read from. */
    private static final String NEUTRAL_TYPE_FQN = "com.example.Order";

    @Nested
    class IsGeneratedTests {

        @Test
        void shouldReturnTrueWhenNeutralTypeCarriesGeneratedMarker() {

            // Arrange
            final FakeSourceType type
                = FakeSourceType.of(NEUTRAL_TYPE_FQN, SourceShape.CONCRETE_CLASS, List.of(), List.of())
                    .withAnnotation(FakeSourceAnnotation.of("javax.annotation.processing.Generated"));

            // Act
            final boolean result = ElementInspector.isGenerated(type);

            // Assert
            assertThat(result).isTrue();
        }

        @Test
        void shouldReturnTrueWhenNeutralTypeCarriesGeneratedMarkerFromAnotherPlatform() {

            // Arrange
            final FakeSourceType type
                = FakeSourceType.of(NEUTRAL_TYPE_FQN, SourceShape.CONCRETE_CLASS, List.of(), List.of())
                    .withAnnotation(FakeSourceAnnotation.of("jakarta.annotation.Generated"));

            // Act
            final boolean result = ElementInspector.isGenerated(type);

            // Assert
            assertThat(result).isTrue();
        }

        @Test
        void shouldReturnFalseWhenNeutralTypeCarriesNoGeneratedMarker() {

            // Arrange
            final FakeSourceType type
                = FakeSourceType.of(NEUTRAL_TYPE_FQN, SourceShape.CONCRETE_CLASS, List.of(), List.of())
                    .withAnnotation(FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.Crud"));

            // Act
            final boolean result = ElementInspector.isGenerated(type);

            // Assert
            assertThat(result).isFalse();
        }
    }
}
