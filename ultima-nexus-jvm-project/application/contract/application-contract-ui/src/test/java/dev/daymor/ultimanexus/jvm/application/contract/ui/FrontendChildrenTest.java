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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FrontendChildren}: which rows of an ordered list are created, updated and removed, and what a
 * list naming a child the parent does not have is refused with.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendChildrenTest {

    /** The collection the fixture edits. */
    private static final String BOOKS = "books";

    /** The input every row carries. */
    private static final String TITLE = "title";

    /** The first book. */
    private static final String DUNE = "Dune";

    /** The second book. */
    private static final String EMMA = "Emma";

    /** What the writer records for Emma created second. */
    private static final String CREATE_EMMA = "create 1 Emma";

    /** An identifier the parent does not have. */
    private static final String ELSEWHERE = "elsewhere";

    /** A numeric input. */
    private static final String PAGES = "pages";

    /** A page count. */
    private static final int TWELVE = 12;

    /** A small count. */
    private static final int THREE = 3;

    /** A stored number. */
    private static final int SEVEN = 7;

    /** Reads a stored book's identifier. */
    private static final Function<String, String> ID_OF = Function.identity();

    @Test
    void shouldCreateRowsWithNoIdentifierAndKeepTheOrderSent() {

        final Recorder recorder = new Recorder();

        FrontendChildren.sync(BOOKS, List.of(), ID_OF, List.of(added(DUNE), added(EMMA)), recorder);

        assertThat(recorder.events).containsExactly("create 0 Dune", CREATE_EMMA);
    }

    @Test
    void shouldUpdateEachKeptRowWithItsNewPlaceAndRemoveTheOnesLeftOut() {

        final Recorder recorder = new Recorder();

        FrontendChildren.sync(BOOKS, List.of("a", "b", "c"), ID_OF, List.of(stored("c", "C"), stored("a", "A")),
            recorder);

        assertThat(recorder.events).containsExactly("delete b", "update c 0 C", "update a 1 A");
    }

    @Test
    void shouldIgnoreAddedRowLeftBlankButNotStoredRowEmptied() {

        final Recorder recorder = new Recorder();

        FrontendChildren.sync(BOOKS, List.of("a"), ID_OF, List.of(stored("a", ""), added(""), added(EMMA)), recorder);

        assertThat(recorder.events).containsExactly("update a 0 ", CREATE_EMMA);
    }

    @Test
    void shouldRefuseRowNamingChildTheParentDoesNotHaveAndWriteNothing() {

        final Recorder recorder = new Recorder();

        assertThatThrownBy(() -> FrontendChildren.sync(BOOKS, List.of("a"), ID_OF,
            List.of(stored("a", "A"), stored(ELSEWHERE, "B")), recorder)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(ELSEWHERE);
        assertThat(recorder.events).isEmpty();
    }

    @Test
    void shouldRefuseTheSameChildTwice() {

        final Recorder recorder = new Recorder();

        assertThatThrownBy(() -> FrontendChildren.sync(BOOKS, List.of("a"), ID_OF,
            List.of(stored("a", "A"), stored("a", "A again")), recorder)).isInstanceOf(InvalidInputException.class);
        assertThat(recorder.events).isEmpty();
    }

    @Test
    void shouldTurnTextIntoValueAndNothingIntoNull() {

        final Integer twelve = FrontendChildren.value(PAGES, " 12 ", Integer::valueOf);
        final Integer blank = FrontendChildren.value(PAGES, "  ", Integer::valueOf);
        final Integer absent = FrontendChildren.value(PAGES, null, Integer::valueOf);

        assertThat(twelve).isEqualTo(TWELVE);
        assertThat(blank).isNull();
        assertThat(absent).isNull();
    }

    @Test
    void shouldRefuseTextThatDoesNotParseNamingTheField() {

        assertThatThrownBy(() -> FrontendChildren.value(PAGES, "many", Integer::valueOf))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(PAGES);
    }

    @Test
    void shouldRefuseMissingValueOfRequiredProperty() {

        assertThatThrownBy(() -> FrontendChildren.required(PAGES, null)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(PAGES);
        assertThat(FrontendChildren.required(PAGES, THREE)).isEqualTo(THREE);
    }

    @Test
    void shouldShowStoredValueAsTextAndNothingAsEmpty() {

        assertThat(FrontendChildren.show(null)).isEmpty();
        assertThat(FrontendChildren.show(SEVEN)).isEqualTo("7");
        assertThat(FrontendChildren.text(null)).isEmpty();
        assertThat(FrontendChildren.text(DUNE)).isEqualTo(DUNE);
    }

    @Test
    void shouldRefuseEmptyRequiredTextNamingTheField() {

        assertThat(FrontendChildren.requiredText(TITLE, DUNE)).isEqualTo(DUNE);
        assertThatThrownBy(() -> FrontendChildren.requiredText(TITLE, " ")).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(TITLE);
        assertThatThrownBy(() -> FrontendChildren.requiredText(TITLE, null)).isInstanceOf(InvalidInputException.class);
    }

    private static UiChildRow added(final String title) {

        return UiChildRow.added(Map.of(TITLE, title));
    }

    private static UiChildRow stored(final String id, final String title) {

        return new UiChildRow(id, Map.of(TITLE, title));
    }

    /** Records what the writer was asked to do, in order. */
    private static final class Recorder implements FrontendChildWriter<String> {

        /** What was done. */
        private final List<String> events = new ArrayList<>();

        @Override
        public void create(final UiChildRow row, final int index) {

            events.add("create " + index + ' ' + row.text(TITLE));
        }

        @Override
        public void update(final String stored, final UiChildRow row, final int index) {

            events.add("update " + stored + ' ' + index + ' ' + row.text(TITLE));
        }

        @Override
        public void delete(final String stored) {

            events.add("delete " + stored);
        }
    }
}
