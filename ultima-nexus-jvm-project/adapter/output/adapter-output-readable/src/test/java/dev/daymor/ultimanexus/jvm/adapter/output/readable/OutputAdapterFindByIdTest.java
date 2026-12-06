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

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OutputAdapterFindById}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutputAdapterFindByIdTest {

    /** String ID used for input. */
    private static final String STRING_ID = "7";

    /** Parsed integer ID after adaptation. */
    private static final int ADAPTED_ID = 7;

    /** Name of the source entity. */
    private static final String SOURCE_NAME = "Source";

    /** Name of the model after adaptation. */
    private static final String MODEL_NAME = "Model-Source";

    private static OutputAdapterFindById<String, Integer, SourceEntity, ModelEntity> createAdapter(
        final Optional<SourceEntity> sourceResult) {

        return new OutputAdapterFindById<>() {

            @Override
            public Optional<SourceEntity> findSourceById(final Integer id) {

                return sourceResult;
            }

            @Override
            public Adaptable<String, Integer, Optional<ModelEntity>> findByIdInputAdapters() {

                return Adaptable.from(Integer::parseInt);
            }

            @Override
            public
                Adaptable<Optional<SourceEntity>, Optional<ModelEntity>, Optional<ModelEntity>>
                findByIdOutputAdapters() {

                return Adaptable.from(opt -> opt.map(s -> new ModelEntity(s.key(), "Model-" + s.name())));
            }
        };
    }

    @Nested
    class FindByIdTests {

        @Test
        void shouldReturnAdaptedModelWhenSourceFound() {

            // Arrange
            final SourceEntity source = new SourceEntity(ADAPTED_ID, SOURCE_NAME);
            final OutputAdapterFindById<String, Integer, SourceEntity, ModelEntity> adapter
                = createAdapter(Optional.of(source));

            // Act
            final Optional<ModelEntity> result = adapter.findById(STRING_ID);

            // Assert
            assertThat(result).isPresent();
            assertThat(result.get().name()).isEqualTo(MODEL_NAME);
        }

        @Test
        void shouldReturnEmptyWhenSourceNotFound() {

            // Arrange
            final OutputAdapterFindById<String, Integer, SourceEntity, ModelEntity> adapter
                = createAdapter(Optional.empty());

            // Act
            final Optional<ModelEntity> result = adapter.findById(STRING_ID);

            // Assert
            assertThat(result).isEmpty();
        }
    }

    @Nested
    class FindSourceByIdTests {

        @Test
        void shouldDelegateToSourceLookupWhenCalled() {

            // Arrange
            final SourceEntity source = new SourceEntity(ADAPTED_ID, SOURCE_NAME);
            final OutputAdapterFindById<String, Integer, SourceEntity, ModelEntity> adapter
                = createAdapter(Optional.of(source));

            // Act
            final Optional<SourceEntity> result = adapter.findSourceById(ADAPTED_ID);

            // Assert
            assertThat(result).contains(source);
        }
    }

    /**
     * Source entity from the persistence layer.
     *
     * @param key  The entity ID.
     * @param name The entity name.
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
     * @param key  The entity ID.
     * @param name The entity name.
     */
    private record ModelEntity(int key, String name) implements Identifiable<String> {

        @Override
        @Nullable
        public String getId() {

            return String.valueOf(key);
        }

        @Override
        public int compareTo(final Identifiable<String> other) {

            return getId().compareTo(other.getId());
        }
    }
}
