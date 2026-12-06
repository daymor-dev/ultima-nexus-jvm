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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.graphql.BatchLoaderPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RelationshipBatchLoader}.
 *
 * @author Malcolm Rozé
 * @see    RelationshipBatchLoader
 * @since  0.9.0
 */
class RelationshipBatchLoaderTest {

    /** The identifier of the first related row. */
    private static final long FIRST_KEY = 1L;

    /** The identifier of the second related row. */
    private static final long SECOND_KEY = 2L;

    /** An identifier no related row carries. */
    private static final long MISSING_KEY = 99L;

    /** The number of parents sharing one key, proving the load is not per-parent. */
    private static final int SHARED_PARENT_COUNT = 3;

    /** The loader under test. */
    private final RelationshipBatchLoader loader = new RelationshipBatchLoader();

    @Test
    @DisplayName("A to-one load asks the loader once for the whole page")
    void shouldQueryOnceWhenManyParentsShareKeys() {

        // Arrange
        final List<Parent> parents = new ArrayList<>();

        for (int index = 0; index < SHARED_PARENT_COUNT; index++) {

            parents.add(new Parent("parent" + index, FIRST_KEY));
        }
        final AtomicInteger calls = new AtomicInteger();
        final BatchLoaderPort<Long, Child> port = ids -> {

            calls.incrementAndGet();
            return Map.of(FIRST_KEY, new Child(FIRST_KEY, null));
        };

        // Act
        final Map<Parent, Child> byParent = loader.loadToOne(parents, Parent::key, port);

        // Assert
        assertThat(calls).hasValue(1);
        assertThat(byParent).hasSize(SHARED_PARENT_COUNT);
    }

    @Test
    @DisplayName("A to-one load deduplicates the keys it asks for")
    void shouldRequestDistinctKeysWhenParentsRepeatThem() {

        // Arrange
        final List<Parent> parents
            = List.of(new Parent("a", FIRST_KEY), new Parent("b", FIRST_KEY), new Parent("c", SECOND_KEY));
        final List<Long> requested = new ArrayList<>();
        final BatchLoaderPort<Long, Child> port = ids -> {

            requested.addAll(ids);
            return Map.of(FIRST_KEY, new Child(FIRST_KEY, null), SECOND_KEY, new Child(SECOND_KEY, null));
        };

        // Act
        loader.loadToOne(parents, Parent::key, port);

        // Assert
        assertThat(requested).containsExactly(FIRST_KEY, SECOND_KEY);
    }

    @Test
    @DisplayName("A parent whose key matched nothing is absent rather than failing")
    void shouldOmitParentWhenKeyMatchesNothing() {

        // Arrange
        final Parent found = new Parent("found", FIRST_KEY);
        final Parent missing = new Parent("missing", MISSING_KEY);
        final BatchLoaderPort<Long, Child> port = ids -> Map.of(FIRST_KEY, new Child(FIRST_KEY, null));

        // Act
        final Map<Parent, Child> byParent = loader.loadToOne(List.of(found, missing), Parent::key, port);

        // Assert
        assertThat(byParent).containsOnlyKeys(found);
    }

    @Test
    @DisplayName("A page whose parents reference nothing skips the query entirely")
    void shouldSkipQueryWhenNoParentReferencesAnything() {

        // Arrange
        final List<Parent> parents = List.of(new Parent("a", null), new Parent("b", null));
        final AtomicInteger calls = new AtomicInteger();
        final BatchLoaderPort<Long, Child> port = ids -> {

            calls.incrementAndGet();
            return Map.of();
        };

        // Act
        final Map<Parent, Child> byParent = loader.loadToOne(parents, Parent::key, port);

        // Assert
        assertThat(calls).hasValue(0);
        assertThat(byParent).isEmpty();
    }

    @Test
    @DisplayName("A to-many grouping hands each row back to its owning parent")
    void shouldGroupRowsOntoOwnersWhenGroupingToMany() {

        // Arrange
        final Parent first = new Parent("first", FIRST_KEY);
        final Parent second = new Parent("second", SECOND_KEY);
        final Child firstRow = new Child(10L, FIRST_KEY);
        final Child secondRow = new Child(11L, FIRST_KEY);
        final Child thirdRow = new Child(12L, SECOND_KEY);

        // Act
        final Map<Parent, List<Child>> byParent = loader.groupToMany(List.of(first, second), Parent::key,
            List.of(firstRow, secondRow, thirdRow), Child::owner);

        // Assert
        assertThat(byParent.get(first)).containsExactly(firstRow, secondRow);
        assertThat(byParent.get(second)).containsExactly(thirdRow);
    }

    @Test
    @DisplayName("A parent with no related rows answers with an empty list")
    void shouldAnswerEmptyListWhenParentOwnsNoRow() {

        // Arrange
        final Parent childless = new Parent("childless", SECOND_KEY);

        // Act
        final Map<Parent, List<Child>> byParent
            = loader.groupToMany(List.of(childless), Parent::key, List.of(new Child(10L, FIRST_KEY)), Child::owner);

        // Assert
        assertThat(byParent).containsKey(childless);
        assertThat(byParent.get(childless)).isEmpty();
    }

    /**
     * A parent referencing a related row by key.
     *
     * @param name the parent's name.
     * @param key  the foreign key, or {@code null}.
     */
    private record Parent(String name, @Nullable Long key) {}

    /**
     * A related row owned by a parent.
     *
     * @param id    the row's identifier.
     * @param owner the owning parent's key, or {@code null}.
     */
    private record Child(Long id, @Nullable Long owner) {}
}
