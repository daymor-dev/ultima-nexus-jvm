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
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OutputAdapterSave}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutputAdapterSaveTest {

    /** ID assigned by the source after persistence. */
    private static final int PERSISTED_ID = 99;

    /** Name of the model to save. */
    private static final String MODEL_NAME = "Model";

    /** Name of the source entity after adaptation. */
    private static final String SOURCE_NAME = "Source-Model";

    /** Name of the returned model after round-trip adaptation. */
    private static final String RETURNED_NAME = "Model-Source-Model";

    private static OutputAdapterSave<SourceEntity, ModelEntity> createAdapter() {

        return new OutputAdapterSave<>() {

            @Override
            public SourceEntity saveSource(final SourceEntity source) {

                return new SourceEntity(PERSISTED_ID, source.name());
            }

            @Override
            public Adaptable<ModelEntity, SourceEntity, ModelEntity> saveInputAdapters() {

                return Adaptable.from(m -> new SourceEntity(null, "Source-" + m.name()));
            }

            @Override
            public Adaptable<SourceEntity, ModelEntity, ModelEntity> saveOutputAdapters() {

                return Adaptable.from(s -> new ModelEntity(s.getId(), "Model-" + s.name()));
            }
        };
    }

    @Nested
    class SaveTests {

        @Test
        void shouldAdaptAndPersistWhenSaveCalled() {

            // Arrange
            final OutputAdapterSave<SourceEntity, ModelEntity> adapter = createAdapter();
            final ModelEntity model = new ModelEntity(null, MODEL_NAME);

            // Act
            final ModelEntity result = adapter.save(model);

            // Assert
            assertThat(result.name()).isEqualTo(RETURNED_NAME);
            assertThat(result.getId()).isNotNull();
        }
    }

    @Nested
    class SaveSourceTests {

        @Test
        void shouldDelegateToSourcePersistenceWhenCalled() {

            // Arrange
            final OutputAdapterSave<SourceEntity, ModelEntity> adapter = createAdapter();
            final SourceEntity source = new SourceEntity(null, SOURCE_NAME);

            // Act
            final SourceEntity result = adapter.saveSource(source);

            // Assert
            assertThat(result.getId()).isEqualTo(PERSISTED_ID);
            assertThat(result.name()).isEqualTo(SOURCE_NAME);
        }
    }

    /**
     * Source entity from the persistence layer.
     *
     * @param id   the entity identifier
     * @param name the entity name
     */
    private record SourceEntity(@Nullable Integer id, String name) implements Identifiable<Integer> {

        @Override
        @Nullable
        public Integer getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<Integer> other) {

            final Integer otherId = other.getId();

            if (id == null || otherId == null) {

                return Boolean.compare(otherId == null, id == null);
            }
            return id.compareTo(otherId);
        }
    }

    /**
     * Domain model entity.
     *
     * @param id   the entity identifier
     * @param name the entity name
     */
    private record ModelEntity(@Nullable Integer id, String name) implements Identifiable<Integer> {

        @Override
        @Nullable
        public Integer getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<Integer> other) {

            final Integer otherId = other.getId();

            if (id == null || otherId == null) {

                return Boolean.compare(otherId == null, id == null);
            }
            return id.compareTo(otherId);
        }
    }
}
