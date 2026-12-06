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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link OwnedDataErasure} and the order it erases in.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnedDataErasureTest {

    /** The owned entity other entities reference. */
    private static final String PLAYLIST = "Playlist";

    /** The owned entity referencing {@link #PLAYLIST}. */
    private static final String ENTRY = "Entry";

    /** An entity whose rows reference each other. */
    private static final String CATEGORY = "Category";

    /** The rows the two erasers of the sum test report together. */
    private static final long TOTAL_ROWS = 5;

    /** The owner whose rows are erased. */
    private static final String ALICE = "alice";

    @Test
    void shouldEraseEveryEntityAndSumTheRows() {

        final List<String> calls = new ArrayList<>();
        final OwnedDataErasure erasure
            = new OwnedDataErasure(List.of(eraser("Note", Set.of(), 2, calls), eraser("Tag", Set.of(), 3, calls)));

        assertThat(erasure.eraseAll(ALICE)).isEqualTo(TOTAL_ROWS);
        assertThat(calls).containsExactly("Note:alice", "Tag:alice");
    }

    @Test
    void shouldEraseAnEntityBeforeTheOwnedEntityItReferences() {

        final List<String> calls = new ArrayList<>();
        final OwnedEntityEraser playlist = eraser(PLAYLIST, Set.of(), 1, calls);
        final OwnedEntityEraser entry = eraser(ENTRY, Set.of(PLAYLIST), 1, calls);

        new OwnedDataErasure(List.of(playlist, entry)).eraseAll(ALICE);

        assertThat(calls).containsExactly("Entry:alice", "Playlist:alice");
    }

    @Test
    void shouldReportTheOrderItErasesIn() {

        final OwnedDataErasure erasure = new OwnedDataErasure(List.of(eraser(PLAYLIST, Set.of(), 0, new ArrayList<>()),
            eraser(ENTRY, Set.of(PLAYLIST), 0, new ArrayList<>())));

        assertThat(erasure.entities()).containsExactly(ENTRY, PLAYLIST);
    }

    @Test
    void shouldRefuseEntitiesThatReferenceEachOther() {

        final List<OwnedEntityEraser> cycle
            = List.of(eraser("A", Set.of("B"), 0, new ArrayList<>()), eraser("B", Set.of("A"), 0, new ArrayList<>()));

        assertThatThrownBy(() -> new OwnedDataErasure(cycle)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("cycle");
    }

    @Test
    void shouldIgnoreAnEntityThatPrecedesItself() {

        final List<String> calls = new ArrayList<>();
        final OwnedEntityEraser category = eraser(CATEGORY, Set.of(CATEGORY), 1, calls);
        final OwnedEntityEraser entry = eraser(ENTRY, Set.of(CATEGORY), 1, calls);

        final OwnedDataErasure erasure = new OwnedDataErasure(List.of(category, entry));

        assertThat(erasure.entities()).containsExactly(ENTRY, CATEGORY);
        assertThat(erasure.eraseAll(ALICE)).isEqualTo(2);
    }

    @Test
    void shouldCoverNothingWhenNoEntityIsOwned() {

        assertThat(new OwnedDataErasure(List.of()).eraseAll(ALICE)).isZero();
    }

    private static OwnedEntityEraser eraser(
        final String name, final Set<String> precedes, final long rows, final List<String> calls) {

        return new OwnedEntityEraser() {

            @Override
            public String entityName() {

                return name;
            }

            @Override
            public Set<String> precedes() {

                return precedes;
            }

            @Override
            public long erase(final Object owner) {

                calls.add(name + ':' + owner);
                return rows;
            }
        };
    }
}
