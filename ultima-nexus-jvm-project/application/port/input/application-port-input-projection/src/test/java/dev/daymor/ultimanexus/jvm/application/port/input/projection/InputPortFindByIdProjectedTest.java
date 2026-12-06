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

package dev.daymor.ultimanexus.jvm.application.port.input.projection;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InputPortFindByIdProjected} delegation and
 * not-found handling.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortFindByIdProjectedTest {

    /** ID of the existing stub entity. */
    private static final int EXISTING_ID = 1;

    /** Name carried by the stub projection. */
    private static final String SUMMARY_NAME = "Acme";

    /** ID that does not exist. */
    private static final int MISSING_ID = 999;

    @Test
    void shouldReturnProjectionWhenFound() {

        final InputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, TestSummary> port = createPort();

        final TestSummary result = port.findByIdProjected(EXISTING_ID);

        assertThat(result.id()).isEqualTo(EXISTING_ID);
        assertThat(result.name()).isEqualTo(SUMMARY_NAME);
    }

    @Test
    void shouldThrowNotFoundExceptionCarryingTheEntityNameWhenMissing() {

        final InputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, TestSummary> port = createPort();

        assertThatThrownBy(() -> port.findByIdProjected(MISSING_ID)).isInstanceOf(NotFoundException.class)
            .hasMessageContaining("TestIdentifiable")
            .hasMessageContaining(String.valueOf(MISSING_ID));
    }

    private static InputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, TestSummary> createPort() {

        return new InputPortFindByIdProjected<>() {

            @Override
            public
                OutputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, TestSummary>
                getOutputPortFindByIdProjected() {

                return id -> {

                    if (id == EXISTING_ID) {

                        return Optional.of(new TestSummary(EXISTING_ID, SUMMARY_NAME));
                    }
                    return Optional.empty();
                };
            }

            @SuppressWarnings("unchecked")
            @Override
            public Class<TestIdentifiable<Integer>> getModelClass() {

                return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
            }
        };
    }

    /**
     * Minimal projection record viewing {@link TestIdentifiable}.
     *
     * @param id   The entity identifier.
     * @param name The entity name.
     */
    private record TestSummary(Integer id, String name) implements Projection<TestIdentifiable<Integer>> {

        // Two-leaf scalar projection — no behaviour.
    }
}
