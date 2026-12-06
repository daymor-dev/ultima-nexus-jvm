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

package dev.daymor.ultimanexus.jvm.application.port.input.action;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InputPortAction}: the entity-load seam and a
 * self-mutation orchestration built on it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortActionTest {

    /** ID that exists. */
    private static final int EXISTING_ID = 1;

    /** ID that does not exist. */
    private static final int MISSING_ID = 999;

    /** The name a "rename" self-mutation action applies. */
    private static final String RENAMED = "renamed";

    /** The name the stored entity carries before the action runs. */
    private static final String ORIGINAL = "original";

    // A self-mutation "rename" action: loads the target, calls a pure
    // transform, and saves the result through the neutral seam.
    private static InputPortAction<Integer, TestIdentifiable<Integer>, Integer, TestIdentifiable<Integer>> renameAction(
        final TestIdentifiable<Integer> stored) {

        return new InputPortAction<>() {

            @Override
            public OutputPortFindById<Integer, TestIdentifiable<Integer>> getOutputPortFindById() {

                return id -> {

                    if (id.equals(stored.getId())) {

                        return Optional.of(stored);
                    }
                    return Optional.empty();
                };
            }

            @Override
            public OutputPortSave<TestIdentifiable<Integer>> getOutputPortSave() {

                return model -> model;
            }

            @Override
            public Class<TestIdentifiable<Integer>> getModelClass() {

                @SuppressWarnings("unchecked")
                final Class<TestIdentifiable<Integer>> type
                    = (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
                return type;
            }

            @Override
            public TestIdentifiable<Integer> invoke(final Integer id) {

                final TestIdentifiable<Integer> entity = loadEntity(id);
                final TestIdentifiable<Integer> mutated = new TestIdentifiable<>(entity.getId(), RENAMED);
                return getOutputPortSave().save(mutated);
            }
        };
    }

    @Test
    void shouldLoadCallAndSaveWhenTargetExists() {

        final TestIdentifiable<Integer> stored = new TestIdentifiable<>(EXISTING_ID, ORIGINAL);

        final TestIdentifiable<Integer> result = renameAction(stored).invoke(EXISTING_ID);

        assertThat(result.getId()).isEqualTo(EXISTING_ID);
        assertThat(result.name()).isEqualTo(RENAMED);
    }

    @Test
    void shouldThrowNotFoundWhenTargetIsAbsent() {

        final TestIdentifiable<Integer> stored = new TestIdentifiable<>(EXISTING_ID, ORIGINAL);

        assertThatThrownBy(() -> renameAction(stored).invoke(MISSING_ID)).isInstanceOf(NotFoundException.class);
    }
}
