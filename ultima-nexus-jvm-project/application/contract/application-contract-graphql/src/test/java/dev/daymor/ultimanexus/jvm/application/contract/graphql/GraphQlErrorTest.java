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

package dev.daymor.ultimanexus.jvm.application.contract.graphql;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GraphQlError}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlErrorTest {

    /** The message used across the cases. */
    private static final String MESSAGE = "No Order with that id";

    /** The extension key naming the conflicting version. */
    private static final String VERSION_KEY = "currentVersion";

    /** The version reported back in the conflict extension. */
    private static final int CURRENT_VERSION = 4;

    /** The first extension key added in the ordering case. */
    private static final String FIRST_KEY = "first";

    /** The second extension key added in the ordering case. */
    private static final String SECOND_KEY = "second";

    /** The third extension key added in the ordering case. */
    private static final String THIRD_KEY = "third";

    @Test
    void shouldCarryNoExtensionsWhenBuiltWithoutThem() {

        final GraphQlError error = GraphQlError.of(GraphQlErrorType.NOT_FOUND, MESSAGE);

        assertThat(error.extensions()).isEmpty();
        assertThat(error.type()).isEqualTo(GraphQlErrorType.NOT_FOUND);
    }

    @Test
    void shouldReturnFreshErrorWhenAnExtensionIsAdded() {

        final GraphQlError original = GraphQlError.of(GraphQlErrorType.CONFLICT, MESSAGE);

        final GraphQlError extended = original.withExtension(VERSION_KEY, CURRENT_VERSION);

        assertThat(original.extensions()).isEmpty();
        assertThat(extended.extensions()).containsEntry(VERSION_KEY, CURRENT_VERSION);
    }

    @Test
    void shouldPreserveTheInsertionOrderWhenSeveralExtensionsAdded() {

        final GraphQlError error = GraphQlError.of(GraphQlErrorType.BAD_REQUEST, MESSAGE)
            .withExtension(FIRST_KEY, 1)
            .withExtension(SECOND_KEY, 2)
            .withExtension(THIRD_KEY, 3);

        // Stable order keeps a rendered error byte-identical across runs, so client snapshots do not flap.
        assertThat(List.copyOf(error.extensions().keySet())).containsExactly(FIRST_KEY, SECOND_KEY, THIRD_KEY);
    }
}
