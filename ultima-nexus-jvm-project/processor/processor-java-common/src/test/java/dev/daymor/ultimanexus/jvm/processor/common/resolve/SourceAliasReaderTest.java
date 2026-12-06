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
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral aliased-attribute reader, including the disagreement
 * diagnostic.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceAliasReaderTest {

    /** The annotation the aliased attributes are read from. */
    private static final String MAPPING_FQN = "dev.daymor.ultimanexus.jvm.annotation.Mapping";

    /** The unnamed attribute, which loses when both are written. */
    private static final String FIRST_ATTR = "value";

    /** The named alias, which wins when both are written. */
    private static final String SECOND_ATTR = "path";

    /** The value meaning "not written". */
    private static final String NOT_WRITTEN = "";

    /** The value written on the unnamed attribute. */
    private static final String FIRST_VALUE = "/orders";

    /** The value written on the named alias. */
    private static final String SECOND_VALUE = "/invoices";

    /** The declaration a diagnostic anchors to. */
    private static final String OWNER_FQN = "com.example.Owner";

    private static FakeSourceType owner() {

        return FakeSourceType.of(OWNER_FQN, SourceShape.RECORD, List.of(), List.of());
    }

    private static String read(final FakeSourceAnnotation annotation, final FakeSourceEnvironment environment) {

        return SourceAliasReader.readString(annotation, FIRST_ATTR, SECOND_ATTR, NOT_WRITTEN, environment, owner());
    }

    @Test
    @DisplayName("Should return the default when neither alias is written")
    void shouldReturnDefaultWhenNeitherWritten() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Assert
        assertThat(read(FakeSourceAnnotation.of(MAPPING_FQN), environment)).isEqualTo(NOT_WRITTEN);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should return the unnamed attribute when only it is written")
    void shouldReturnFirstWhenOnlyFirstWritten() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation annotation = FakeSourceAnnotation.of(MAPPING_FQN).with(FIRST_ATTR, FIRST_VALUE);

        // Assert
        assertThat(read(annotation, environment)).isEqualTo(FIRST_VALUE);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should return the named alias when only it is written")
    void shouldReturnSecondWhenOnlySecondWritten() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation annotation = FakeSourceAnnotation.of(MAPPING_FQN).with(SECOND_ATTR, SECOND_VALUE);

        // Assert
        assertThat(read(annotation, environment)).isEqualTo(SECOND_VALUE);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should return the shared value without a diagnostic when both agree")
    void shouldReturnSharedValueWhenBothAgree() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation annotation
            = FakeSourceAnnotation.of(MAPPING_FQN).with(FIRST_ATTR, FIRST_VALUE).with(SECOND_ATTR, FIRST_VALUE);

        // Assert
        assertThat(read(annotation, environment)).isEqualTo(FIRST_VALUE);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should report a diagnostic and prefer the named alias when the two disagree")
    void shouldReportDiagnosticWhenAliasesDisagree() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceAnnotation annotation
            = FakeSourceAnnotation.of(MAPPING_FQN).with(FIRST_ATTR, FIRST_VALUE).with(SECOND_ATTR, SECOND_VALUE);

        // Assert
        assertThat(read(annotation, environment)).isEqualTo(SECOND_VALUE);
        assertThat(environment.recorded().errors()).singleElement()
            .satisfies(error -> assertThat(error).contains(FIRST_ATTR).contains(SECOND_ATTR).contains("aliases"));
    }
}
