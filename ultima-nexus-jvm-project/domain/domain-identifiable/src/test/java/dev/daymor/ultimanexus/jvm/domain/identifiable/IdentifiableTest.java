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

package dev.daymor.ultimanexus.jvm.domain.identifiable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the natural ordering {@link Identifiable} supplies by
 * default.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IdentifiableTest {

    /** An identifier that sorts before {@link #HIGHER}. */
    private static final int LOWER = 1;

    /** An identifier that sorts after {@link #LOWER}. */
    private static final int HIGHER = 2;

    /** Name distinguishing an entity that has no identifier yet. */
    private static final String UNSAVED = "unsaved";

    @Test
    void shouldOrderByIdentifierWhenBothArePresent() {

        final TestIdentifiable<Integer> lower = new TestIdentifiable<>(LOWER);
        final TestIdentifiable<Integer> higher = new TestIdentifiable<>(HIGHER);

        assertThat(lower).isLessThan(higher);
        assertThat(higher).isGreaterThan(lower);
    }

    @Test
    void shouldReportEqualWhenIdentifiersMatch() {

        final TestIdentifiable<Integer> left = new TestIdentifiable<>(LOWER);
        final TestIdentifiable<Integer> right = new TestIdentifiable<>(LOWER);

        assertThat(left).isEqualByComparingTo(right);
    }

    @Test
    void shouldSortUnsavedBeforePersistedWhenIdentifierIsNull() {

        final TestIdentifiable<Integer> unsaved = new TestIdentifiable<>(null, UNSAVED);
        final TestIdentifiable<Integer> persisted = new TestIdentifiable<>(LOWER);

        assertThat(unsaved).isLessThan(persisted);
        assertThat(persisted).isGreaterThan(unsaved);
    }

    @Test
    void shouldReportEqualWhenBothIdentifiersAreNull() {

        final TestIdentifiable<Integer> left = new TestIdentifiable<>(null, "left");
        final TestIdentifiable<Integer> right = new TestIdentifiable<>(null, "right");

        assertThat(left).isEqualByComparingTo(right);
    }

    /**
     * A comparison that answered "equal" whenever either identifier was
     * {@code null} — as every hand-written implementation used to — is not
     * transitive, and leaves a list containing an unsaved entity in its
     * original order. Sorting is the cheapest way to catch that.
     */
    @Test
    void shouldSortConsistentlyWhenTheListMixesSavedAndUnsaved() {

        final TestIdentifiable<Integer> higher = new TestIdentifiable<>(HIGHER);
        final TestIdentifiable<Integer> unsaved = new TestIdentifiable<>(null, UNSAVED);
        final TestIdentifiable<Integer> lower = new TestIdentifiable<>(LOWER);
        final List<TestIdentifiable<Integer>> entities = new ArrayList<>(Arrays.asList(higher, unsaved, lower));

        Collections.sort(entities);

        assertThat(entities).containsExactly(unsaved, lower, higher);
    }
}
