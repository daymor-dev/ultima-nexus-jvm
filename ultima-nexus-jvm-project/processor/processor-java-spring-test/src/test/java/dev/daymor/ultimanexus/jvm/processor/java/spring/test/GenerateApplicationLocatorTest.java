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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GenerateApplicationLocator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateApplicationLocatorTest {

    /** The entity under test. */
    private static final String ENTITY_FQN = "com.example.Order";

    @Test
    @DisplayName("Should find the application among the round's root types for a top-level entity")
    void shouldLocateRoundApplicationWhenEntityIsTopLevel() {

        // Arrange
        final FakeSourceType application = application();
        final FakeSourceType entity = plain(ENTITY_FQN);

        // Act
        final Optional<SourceType> located = GenerateApplicationLocator.locate(entity, List.of(entity, application));

        // Assert
        assertThat(located).containsSame(application);
    }

    @Test
    @DisplayName("Should answer the application class itself when it is the one asking")
    void shouldLocateItselfWhenTypeCarriesGenerateApplication() {

        // Arrange
        final FakeSourceType application = application();

        // Act
        final Optional<SourceType> located = GenerateApplicationLocator.locate(application, List.of());

        // Assert
        assertThat(located).containsSame(application);
    }

    @Test
    @DisplayName("Should find nothing when no type carries @GenerateApplication")
    void shouldLocateNothingWhenNoApplicationExists() {

        // Arrange
        final FakeSourceType entity = plain(ENTITY_FQN);

        // Act
        final Optional<SourceType> located = GenerateApplicationLocator.locate(entity, List.of(entity));

        // Assert
        assertThat(located).isEmpty();
    }

    private static FakeSourceType application() {

        return plain("com.example.Shop")
            .withAnnotation(FakeSourceAnnotation.of(GenerateApplicationLocator.GENERATE_APPLICATION_FQN));
    }

    private static FakeSourceType plain(final String fqn) {

        return FakeSourceType.of(fqn, SourceShape.RECORD, List.of(), List.of());
    }
}
