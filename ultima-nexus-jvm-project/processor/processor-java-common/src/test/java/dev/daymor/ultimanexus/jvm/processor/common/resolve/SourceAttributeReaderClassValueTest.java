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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral {@code Class}-valued attribute reader, in particular
 * that every spelling a compiler front end uses for an unset default resolves
 * to the same absent result.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceAttributeReaderClassValueTest {

    /** The annotation the attribute is read from. */
    private static final String ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Crud";

    /** The {@code Class}-valued attribute under test. */
    private static final String ENTITY_ATTR = "entity";

    /** The declaration the attribute is read from. */
    private static final String OWNER_FQN = "com.example.Owner";

    /** The type a written attribute refers to. */
    private static final String WRITTEN_VALUE = "com.example.Order";

    /** The value meaning "not written". */
    private static final String NOT_WRITTEN = "";

    private static String read(final String attributeValue) {

        final FakeSourceType owner = FakeSourceType.of(OWNER_FQN, SourceShape.RECORD, List.of(), List.of())
            .withAnnotation(FakeSourceAnnotation.of(ANNOTATION_FQN).with(ENTITY_ATTR, attributeValue));

        return SourceAttributeReader.readClassAttribute(owner, ANNOTATION_FQN, ENTITY_ATTR);
    }

    @Test
    @DisplayName("Should return the referenced type when the attribute is written")
    void shouldReturnTypeWhenAttributeIsWritten() {

        // Arrange & Act
        final String resolved = read(WRITTEN_VALUE);

        // Assert
        assertThat(resolved).isEqualTo(WRITTEN_VALUE);
    }

    @Test
    @DisplayName("Should return empty when the attribute defaults to the primitive void sentinel")
    void shouldReturnEmptyWhenAttributeDefaultsToPrimitiveVoid() {

        // Arrange & Act
        final String resolved = read("void");

        // Assert
        assertThat(resolved).isEqualTo(NOT_WRITTEN);
    }

    @Test
    @DisplayName("Should return empty when the attribute defaults to the boxed void sentinel")
    void shouldReturnEmptyWhenAttributeDefaultsToBoxedVoid() {

        // Arrange & Act
        final String resolved = read("java.lang.Void");

        // Assert
        assertThat(resolved).isEqualTo(NOT_WRITTEN);
    }

    @Test
    @DisplayName("Should return empty when the attribute defaults to the Kotlin unit sentinel")
    void shouldReturnEmptyWhenAttributeDefaultsToKotlinUnit() {

        // Arrange & Act
        final String resolved = read("kotlin.Unit");

        // Assert
        assertThat(resolved).isEqualTo(NOT_WRITTEN);
    }

    @Test
    @DisplayName("Should return empty when the annotation is absent")
    void shouldReturnEmptyWhenAnnotationIsAbsent() {

        // Arrange
        final FakeSourceType owner = FakeSourceType.of(OWNER_FQN, SourceShape.RECORD, List.of(), List.of());

        // Act
        final String resolved = SourceAttributeReader.readClassAttribute(owner, ANNOTATION_FQN, ENTITY_ATTR);

        // Assert
        assertThat(resolved).isEqualTo(NOT_WRITTEN);
    }
}
