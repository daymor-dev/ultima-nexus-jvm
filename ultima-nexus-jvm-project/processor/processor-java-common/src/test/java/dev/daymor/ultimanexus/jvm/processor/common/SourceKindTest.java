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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SourceKind}, covering the mapping from a neutral
 * declaration shape to the kind the generators branch on.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceKindTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Subject";

    @Test
    void shouldResolveInterfaceWhenShapeIsInterface() {

        // Arrange
        final SourceType type = typeOf(SourceShape.INTERFACE);

        // Act
        final SourceKind result = SourceKind.resolve(type);

        // Assert
        assertThat(result).isEqualTo(SourceKind.INTERFACE);
    }

    @Test
    void shouldResolveAbstractClassWhenShapeIsAbstractClass() {

        // Arrange
        final SourceType type = typeOf(SourceShape.ABSTRACT_CLASS);

        // Act
        final SourceKind result = SourceKind.resolve(type);

        // Assert
        assertThat(result).isEqualTo(SourceKind.ABSTRACT_CLASS);
    }

    @Test
    void shouldResolveRecordWhenShapeIsRecord() {

        // Arrange
        final SourceType type = typeOf(SourceShape.RECORD);

        // Act
        final SourceKind result = SourceKind.resolve(type);

        // Assert
        assertThat(result).isEqualTo(SourceKind.RECORD);
    }

    @Test
    void shouldResolveConcreteClassWhenShapeIsConcreteClass() {

        // Arrange
        final SourceType type = typeOf(SourceShape.CONCRETE_CLASS);

        // Act
        final SourceKind result = SourceKind.resolve(type);

        // Assert
        assertThat(result).isEqualTo(SourceKind.CONCRETE_CLASS);
    }

    @Test
    void shouldResolveConcreteClassWhenShapeIsEnum() {

        // Arrange
        // An enum is not a generation target, so it falls through to the concrete-class branch
        // rather than getting a kind of its own.
        final SourceType type = typeOf(SourceShape.ENUM);

        // Act
        final SourceKind result = SourceKind.resolve(type);

        // Assert
        assertThat(result).isEqualTo(SourceKind.CONCRETE_CLASS);
    }

    private static SourceType typeOf(final SourceShape shape) {

        return FakeSourceType.of(OWNER, shape, List.of(), List.of());
    }
}
