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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputPortFactoryAction}: a static-factory action
 * builds and persists a new entity with no target to load.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortFactoryActionTest {

    /** The id the persistence layer assigns to the produced entity. */
    private static final int ASSIGNED_ID = 7;

    /** The name the factory action gives the produced entity. */
    private static final String CREATED = "created";

    // A "createDraft" static-factory action: builds a new entity and saves
    // it, with persistence assigning the id.
    private static
        InputPortFactoryAction<TestIdentifiable<Integer>, String, TestIdentifiable<Integer>> createDraftAction() {

        return new InputPortFactoryAction<>() {

            @Override
            public OutputPortSave<TestIdentifiable<Integer>> getOutputPortSave() {

                return model -> new TestIdentifiable<>(ASSIGNED_ID, model.name());
            }

            @Override
            public TestIdentifiable<Integer> invoke(final String name) {

                final TestIdentifiable<Integer> created = new TestIdentifiable<>(null, name);
                return getOutputPortSave().save(created);
            }
        };
    }

    @Test
    void shouldBuildAndPersistWithoutLoadingAnyTarget() {

        final TestIdentifiable<Integer> result = createDraftAction().invoke(CREATED);

        assertThat(result.getId()).isEqualTo(ASSIGNED_ID);
        assertThat(result.name()).isEqualTo(CREATED);
    }
}
