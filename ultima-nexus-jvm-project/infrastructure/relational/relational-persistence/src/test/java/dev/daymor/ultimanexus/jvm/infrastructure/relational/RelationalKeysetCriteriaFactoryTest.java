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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalKeysetCriteriaFactory.Traversal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationalKeysetCriteriaFactory}, which turns a cursor into
 * the lexicographic predicate that positions a keyset-paginated query.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalKeysetCriteriaFactoryTest {

    /** Every key sorts ascending. */
    private static final List<Boolean> ALL_ASCENDING = List.of(true, true);

    /** The first key sorts descending, the trailing id ascending. */
    private static final List<Boolean> NAME_DESCENDING = List.of(false, true);

    /** Paging forward, away from the cursor. */
    private static final Traversal FORWARD = Traversal.AFTER;

    /** Paging backward, toward the cursor. */
    private static final Traversal BACKWARD = Traversal.BEFORE;

    /** The id of the boundary row. */
    private static final int BOUNDARY_ID = 7;

    private static PageRequest.Cursor cursor() {

        final Map<String, Object> keyset = new LinkedHashMap<>();
        keyset.put("name", "Acme");
        keyset.put("id", BOUNDARY_ID);
        return PageRequest.Cursor.forKeyset(keyset);
    }

    @Test
    void shouldCompareLexicographicallyWhenPagingForwardOnAscendingKeys() {

        // Act
        final Criteria criteria = RelationalKeysetCriteriaFactory.toCriteria(cursor(), ALL_ASCENDING, FORWARD);

        // Assert — a row is after the cursor when it sorts past 'Acme', or ties on 'Acme' and its id
        // breaks the tie forward.
        assertThat(criteria.toString()).as("lexicographic forward predicate")
            .isEqualTo("name > 'Acme' OR (name = 'Acme' AND (id > 7))");
    }

    @Test
    void shouldInvertEveryComparisonWhenPagingBackward() {

        // Act
        final Criteria criteria = RelationalKeysetCriteriaFactory.toCriteria(cursor(), ALL_ASCENDING, BACKWARD);

        // Assert — the mirror image of the forward predicate
        assertThat(criteria.toString()).as("lexicographic backward predicate")
            .isEqualTo("name < 'Acme' OR (name = 'Acme' AND (id < 7))");
    }

    @Test
    void shouldCompareTheDescendingKeyInItsOwnDirectionWhenPagingForward() {

        // Act
        final Criteria criteria = RelationalKeysetCriteriaFactory.toCriteria(cursor(), NAME_DESCENDING, FORWARD);

        // Assert — a DESC key advances with '<', while the ASC tiebreaker still advances with '>'
        assertThat(criteria.toString()).as("mixed-direction forward predicate")
            .isEqualTo("name < 'Acme' OR (name = 'Acme' AND (id > 7))");
    }

    @Test
    void shouldMatchEveryRowWhenTheCursorHasNoKeys() {

        // Arrange — a cursor whose keyset is empty cannot bound anything.
        final PageRequest.Cursor empty = new EmptyCursor();

        // Act
        final Criteria criteria = RelationalKeysetCriteriaFactory.toCriteria(empty, List.of(), FORWARD);

        // Assert
        assertThat(criteria.isEmpty()).as("an unbounded cursor must not filter any row out").isTrue();
    }

    /**
     * A cursor with no key entries — unreachable through
     * {@link PageRequest.Cursor#forKeyset(Map)}, which rejects an empty
     * keyset, so the degenerate case is constructed directly.
     */
    private static final class EmptyCursor implements PageRequest.Cursor {

        @Override
        public int size() {

            return 0;
        }

        @Override
        public Object get(final int index) {

            throw new IndexOutOfBoundsException(index);
        }

        @Override
        public List<Object> elements() {

            return List.of();
        }

        @Override
        public Map<String, Object> keyset() {

            return Map.of();
        }
    }
}
