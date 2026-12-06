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

package dev.daymor.ultimanexus.jvm.adapter.output.readable;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OutputAdapterExistsById}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutputAdapterExistsByIdTest {

    /** String ID used for input. */
    private static final String STRING_ID = "42";

    /** Parsed integer ID after adaptation. */
    private static final int ADAPTED_ID = 42;

    private static OutputAdapterExistsById<String, Integer> createAdapter(final boolean exists) {

        return new OutputAdapterExistsById<>() {

            @Override
            public Boolean sourceExistsById(final Integer id) {

                return exists;
            }

            @Override
            public Adaptable<String, Integer, Boolean> existsByIdInputAdapters() {

                return Adaptable.from(Integer::parseInt);
            }

            @Override
            public Adaptable<Boolean, Boolean, Boolean> existsByIdOutputAdapters() {

                return Adaptable.identity();
            }
        };
    }

    @Nested
    class ExistsByIdTests {

        @Test
        void shouldReturnTrueWhenSourceExists() {

            // Arrange
            final OutputAdapterExistsById<String, Integer> adapter = createAdapter(true);

            // Act
            final boolean result = adapter.existsById(STRING_ID);

            // Assert
            assertThat(result).isTrue();
        }

        @Test
        void shouldReturnFalseWhenSourceDoesNotExist() {

            // Arrange
            final OutputAdapterExistsById<String, Integer> adapter = createAdapter(false);

            // Act
            final boolean result = adapter.existsById(STRING_ID);

            // Assert
            assertThat(result).isFalse();
        }
    }

    @Nested
    class SourceExistsByIdTests {

        @Test
        void shouldDelegateToSourceCheckWhenCalled() {

            // Arrange
            final OutputAdapterExistsById<String, Integer> adapter = createAdapter(true);

            // Act
            final Boolean result = adapter.sourceExistsById(ADAPTED_ID);

            // Assert
            assertThat(result).isTrue();
        }
    }
}
