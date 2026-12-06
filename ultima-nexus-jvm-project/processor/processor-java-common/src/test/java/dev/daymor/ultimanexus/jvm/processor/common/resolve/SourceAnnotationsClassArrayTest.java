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
 * Verifies the neutral {@code Class[]} attribute reader.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceAnnotationsClassArrayTest {

    /** The annotation carrying the probed attribute. */
    private static final String SCHEMA_FQN = "dev.daymor.ultimanexus.jvm.annotation.Schema";

    /** The probed attribute. */
    private static final String LISTENERS_ATTR = "listeners";

    /** The probe type's qualified name. */
    private static final String ORDER_FQN = "com.example.Order";

    /** The first referenced class, written before the second. */
    private static final String FIRST_LISTENER = "com.example.AuditListener";

    /** The second referenced class. */
    private static final String SECOND_LISTENER = "com.example.MetricsListener";

    private static FakeSourceType order() {

        return FakeSourceType.of(ORDER_FQN, SourceShape.RECORD, List.of(), List.of());
    }

    @Test
    @DisplayName("Should read the referenced class names in the order the author wrote them")
    void shouldReadClassNamesInDeclarationOrder() {

        // Arrange
        final FakeSourceType type = order().withAnnotation(
            FakeSourceAnnotation.of(SCHEMA_FQN).with(LISTENERS_ATTR, List.of(FIRST_LISTENER, SECOND_LISTENER)));

        // Assert
        assertThat(SourceAnnotations.readClassArray(type, SCHEMA_FQN, LISTENERS_ATTR)).containsExactly(FIRST_LISTENER,
            SECOND_LISTENER);
    }

    @Test
    @DisplayName("Should read an empty list when the annotation is absent")
    void shouldReadEmptyListWhenAnnotationAbsent() {

        // Assert
        assertThat(SourceAnnotations.readClassArray(order(), SCHEMA_FQN, LISTENERS_ATTR)).isEmpty();
    }

    @Test
    @DisplayName("Should read an empty list when the attribute is absent from a present annotation")
    void shouldReadEmptyListWhenAttributeAbsent() {

        // Arrange
        final FakeSourceType type = order().withAnnotation(FakeSourceAnnotation.of(SCHEMA_FQN));

        // Assert
        assertThat(SourceAnnotations.readClassArray(type, SCHEMA_FQN, LISTENERS_ATTR)).isEmpty();
    }
}
