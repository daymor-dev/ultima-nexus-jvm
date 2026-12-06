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

package dev.daymor.ultimanexus.jvm.adapter.input.writable;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterSave}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterSaveTest {

    /** Name used in save input. */
    private static final String INPUT_NAME = "NewEntity";

    /** ID assigned after save. */
    private static final int SAVED_ID = 99;

    /** Output prefix for the adapted result. */
    private static final String OUTPUT_PREFIX = "saved:";

    /** Expected output after the full pipeline. */
    private static final String EXPECTED_OUTPUT = OUTPUT_PREFIX + INPUT_NAME + SAVED_ID;

    private static InputPortSave<Integer, TestIdentifiable<Integer>> createPort() {

        return new InputPortSave<>() {

            @Override
            public OutputPortSave<TestIdentifiable<Integer>> getOutputPortSave() {

                return null;
            }

            @SuppressWarnings("unchecked")
            @Override
            public Class<TestIdentifiable<Integer>> getModelClass() {

                return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
            }

            @Override
            public TestIdentifiable<Integer> save(final TestIdentifiable<Integer> model) {

                return new TestIdentifiable<>(SAVED_ID, model.name());
            }
        };
    }

    private static InputAdapterSave<String, Integer, String, TestIdentifiable<Integer>, String> createAdapter() {

        return new InputAdapterSave<>() {

            @Override
            public InputPortSave<Integer, TestIdentifiable<Integer>> getInputPortSave() {

                return createPort();
            }

            @Override
            public Adaptable<String, TestIdentifiable<Integer>, String> saveInputAdapters() {

                return Adaptable.from(name -> new TestIdentifiable<>(null, name));
            }

            @Override
            public Adaptable<TestIdentifiable<Integer>, String, String> saveOutputAdapters() {

                return Adaptable.from(e -> OUTPUT_PREFIX + e.name() + e.getId());
            }
        };
    }

    @Nested
    class SaveTests {

        @Test
        void shouldReturnAdaptedOutputWhenSaveSucceeds() {

            // Arrange
            final InputAdapterSave<String, Integer, String, TestIdentifiable<Integer>, String> adapter
                = createAdapter();

            // Act
            final String result = adapter.save(INPUT_NAME);

            // Assert
            assertThat(result).isEqualTo(EXPECTED_OUTPUT);
        }
    }

    @Nested
    class SaveModelTests {

        @Test
        void shouldDelegateToInputPortWhenCalled() {

            // Arrange
            final InputAdapterSave<String, Integer, String, TestIdentifiable<Integer>, String> adapter
                = createAdapter();
            final TestIdentifiable<Integer> entity = new TestIdentifiable<>(null, INPUT_NAME);

            // Act
            final TestIdentifiable<Integer> result = adapter.saveModel(entity);

            // Assert
            assertThat(result.getId()).isEqualTo(SAVED_ID);
            assertThat(result.name()).isEqualTo(INPUT_NAME);
        }
    }
}
