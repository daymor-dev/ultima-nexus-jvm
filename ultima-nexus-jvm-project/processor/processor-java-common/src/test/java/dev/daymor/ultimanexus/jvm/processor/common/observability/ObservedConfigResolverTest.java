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

package dev.daymor.ultimanexus.jvm.processor.common.observability;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ObservedConfigResolver} covering the span name, the
 * operation selection, and the absent-annotation default.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ObservedConfigResolverTest {

    /** The {@code @Observed} annotation FQN. */
    private static final String OBSERVED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Observed";

    /** The {@code spanName} attribute name. */
    private static final String SPAN_NAME = "spanName";

    /** An explicit span name. */
    private static final String BILLING = "billing";

    /** The generated {@code save} method name. */
    private static final String SAVE = "save";

    /** The generated {@code findById} method name. */
    private static final String FIND_BY_ID = "findById";

    /** The generated {@code saveAll} method name. */
    private static final String SAVE_ALL = "saveAll";

    @Test
    void shouldReturnDisabledWhenAnnotationAbsent() {

        // Arrange, Act
        final ObservedConfig config = ObservedConfigResolver.resolve(typeWith());

        // Assert
        assertThat(config.enabled()).isFalse();
        assertThat(config.spanName()).isEmpty();
    }

    @Test
    void shouldReturnEnabledWithEmptyPrefixWhenBareAnnotation() {

        // Arrange, Act
        final ObservedConfig config = ObservedConfigResolver.resolve(typeWith(observed()));

        // Assert
        assertThat(config.enabled()).isTrue();
        assertThat(config.spanName()).isEmpty();
    }

    @Test
    void shouldReadSpanNameWhenPresent() {

        // Arrange, Act
        final ObservedConfig config = ObservedConfigResolver.resolve(typeWith(observed().with(SPAN_NAME, BILLING)));

        // Assert
        assertThat(config.enabled()).isTrue();
        assertThat(config.spanName()).isEqualTo(BILLING);
    }

    @Test
    void shouldObserveAllWhenNoOperationsSelected() {

        // Arrange, Act
        final ObservedConfig config = ObservedConfigResolver.resolve(typeWith(observed()));

        // Assert
        assertThat(config.observes(SAVE)).isTrue();
        assertThat(config.observes(FIND_BY_ID)).isTrue();
    }

    @Test
    void shouldMapSelectedOperationsToMethodNames() {

        // Arrange
        final FakeSourceAnnotation annotation = observed().with("operations",
            List.of("SAVE", "DELETE_BY_ID", "PATCH_BY_ID", "SAVE_ALL", "DELETE_FILTERED"));

        // Act
        final ObservedConfig config = ObservedConfigResolver.resolve(typeWith(annotation));

        // Assert
        assertThat(config.operations()).containsExactlyInAnyOrder(SAVE, "deleteById", "applyPatchById", SAVE_ALL,
            "deleteAllFiltered");
        assertThat(config.observes(SAVE)).isTrue();
        assertThat(config.observes(SAVE_ALL)).isTrue();
        assertThat(config.observes(FIND_BY_ID)).isFalse();
    }

    private static FakeSourceAnnotation observed() {

        return FakeSourceAnnotation.of(OBSERVED_FQN);
    }

    private static SourceType typeWith(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of("com.example.Company", SourceShape.RECORD, List.of(), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }
}
