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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the default stable ordering the {@link FrontendDataAccessor}
 * imposes on the list view.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendDataAccessorTest {

    /** A first ordered identifier. */
    private static final UUID ID_A = UUID.fromString("00000000-0000-0000-0000-000000000001");

    /** A second ordered identifier. */
    private static final UUID ID_B = UUID.fromString("00000000-0000-0000-0000-000000000002");

    /** A third ordered identifier. */
    private static final UUID ID_C = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Test
    void shouldOrderByIdentifierWhenSourceOrderIsArbitrary() {

        final FrontendDataAccessor<Row, UUID> accessor
            = accessorReturning(new Row(ID_C, "c"), new Row(ID_A, "a"), new Row(ID_B, "b"));

        final List<Row> ordered = accessor.findAllOrdered();

        assertThat(ordered).extracting(Row::id).containsExactly(ID_A, ID_B, ID_C);
    }

    @Test
    void shouldRenderSameOrderAcrossRepeatedCalls() {

        final FrontendDataAccessor<Row, UUID> accessor
            = accessorReturning(new Row(ID_B, "b"), new Row(ID_C, "c"), new Row(ID_A, "a"));

        assertThat(accessor.findAllOrdered()).containsExactlyElementsOf(accessor.findAllOrdered());
    }

    @Test
    void shouldSortEntitiesWithoutIdentifierLast() {

        final FrontendDataAccessor<Row, UUID> accessor = accessorReturning(new Row(null, "none"), new Row(ID_A, "a"));

        assertThat(accessor.findAllOrdered()).extracting(Row::id).containsExactly(ID_A, null);
    }

    @Test
    void shouldReturnEmptyListWhenNoEntities() {

        assertThat(accessorReturning().findAllOrdered()).isEmpty();
    }

    private static FrontendDataAccessor<Row, UUID> accessorReturning(final Row... rows) {

        return new FrontendDataAccessor<>() {

            @Override
            public List<Row> findAll() {

                return List.of(rows);
            }

            @Override
            public @Nullable Row findById(final UUID id) {

                // Unused by the ordering tests.
                return null;
            }

            @Override
            public void deleteById(final UUID id) {

                // Unused by the ordering tests.
            }

            @Override
            public @Nullable UUID idOf(final Row model) {

                return model.id();
            }
        };
    }

    /**
     * A minimal row carrying an identifier and a label.
     *
     * @param id    the row identifier, or {@code null} when not yet persisted
     * @param label the row label
     */
    private record Row(@Nullable UUID id, String label) {}
}
