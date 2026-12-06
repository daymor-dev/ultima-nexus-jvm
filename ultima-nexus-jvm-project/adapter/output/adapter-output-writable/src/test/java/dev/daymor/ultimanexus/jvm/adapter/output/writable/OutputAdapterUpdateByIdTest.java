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

package dev.daymor.ultimanexus.jvm.adapter.output.writable;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.BiAdaptable;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OutputAdapterUpdateById}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutputAdapterUpdateByIdTest {

    /** String ID used for input. */
    private static final String STRING_ID = "10";

    /** Parsed integer ID after adaptation. */
    private static final int ADAPTED_ID = 10;

    /** Name of the model to update. */
    private static final String MODEL_NAME = "Updated";

    /** Name of the source entity after adaptation. */
    private static final String SOURCE_NAME = "Source-Updated";

    /** Name of the returned model after round-trip. */
    private static final String RETURNED_NAME = "Model-Source-Updated";

    private static OutputAdapterUpdateById<String, Integer, SourceEntity, ModelEntity> createAdapter() {

        return new OutputAdapterUpdateById<>() {

            @Override
            public SourceEntity updateSourceById(final Integer id, final SourceEntity source) {

                return new SourceEntity(id, source.name());
            }

            @Override
            public BiAdaptable<String, ModelEntity, Integer, SourceEntity, ModelEntity> updateByIdInputAdapters() {

                return BiAdaptable.from(Integer::parseInt, m -> new SourceEntity(ADAPTED_ID, "Source-" + m.name()));
            }

            @Override
            public Adaptable<SourceEntity, ModelEntity, ModelEntity> updateByIdOutputAdapters() {

                return Adaptable.from(s -> new ModelEntity(String.valueOf(s.getId()), "Model-" + s.name()));
            }
        };
    }

    @Nested
    class UpdateByIdTests {

        @Test
        void shouldAdaptAndUpdateWhenUpdateCalled() {

            // Arrange
            final OutputAdapterUpdateById<String, Integer, SourceEntity, ModelEntity> adapter = createAdapter();
            final ModelEntity model = new ModelEntity(STRING_ID, MODEL_NAME);

            // Act
            final ModelEntity result = adapter.updateById(STRING_ID, model);

            // Assert
            assertThat(result.name()).isEqualTo(RETURNED_NAME);
        }
    }

    @Nested
    class UpdateSourceByIdTests {

        @Test
        void shouldDelegateToSourceUpdateWhenCalled() {

            // Arrange
            final OutputAdapterUpdateById<String, Integer, SourceEntity, ModelEntity> adapter = createAdapter();
            final SourceEntity source = new SourceEntity(ADAPTED_ID, SOURCE_NAME);

            // Act
            final SourceEntity result = adapter.updateSourceById(ADAPTED_ID, source);

            // Assert
            assertThat(result.getId()).isEqualTo(ADAPTED_ID);
            assertThat(result.name()).isEqualTo(SOURCE_NAME);
        }
    }

    /**
     * Source entity from the persistence layer.
     *
     * @param key  the entity identifier
     * @param name the entity name
     */
    private record SourceEntity(int key, String name) implements Identifiable<Integer> {

        @Override
        @Nullable
        public Integer getId() {

            return key;
        }

        @Override
        public int compareTo(final Identifiable<Integer> other) {

            return Integer.compare(key, other.getId());
        }
    }

    /**
     * Domain model entity.
     *
     * @param id   the entity identifier
     * @param name the entity name
     */
    private record ModelEntity(String id, String name) implements Identifiable<String> {

        @Override
        @Nullable
        public String getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<String> other) {

            return id.compareTo(other.getId());
        }
    }
}
