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
import java.util.function.Function;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the options a searching picker opens with.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendPickerSearchTest {

    /** A team on the first page. */
    private static final FrontendOption OPERATIONS = new FrontendOption("ops", "Operations");

    /** A team past the first page. */
    private static final FrontendOption ARCHIVE = new FrontendOption("arc", "Archive");

    /** An identifier nobody can read. */
    private static final String GONE = "gone";

    /** Answers the first page, whatever the term. */
    private static final Function<String, List<FrontendOption>> FIRST_PAGE = term -> List.of(OPERATIONS);

    @Test
    void shouldOpenOnTheFirstPageWhenNothingIsChosen() {

        final FrontendPickerSearch search = new FrontendPickerSearch(FIRST_PAGE, id -> ARCHIVE);

        assertThat(search.opening("")).containsExactly(OPERATIONS);
    }

    @Test
    void shouldNotLookTheChosenRowUpWhenThePageHoldsIt() {

        final FrontendPickerSearch search = new FrontendPickerSearch(FIRST_PAGE, id -> {

            throw new AssertionError("the page already holds the chosen row");
        });

        assertThat(search.opening("ops")).containsExactly(OPERATIONS);
    }

    @Test
    void shouldKeepTheChosenRowThatIsPastTheFirstPage() {

        final FrontendPickerSearch search = new FrontendPickerSearch(FIRST_PAGE, id -> ARCHIVE);

        assertThat(search.opening("arc")).containsExactly(OPERATIONS, ARCHIVE);
    }

    @Test
    void shouldKeepTheChosenRowTheViewerMayNoLongerReadLabelledByItsIdentifier() {

        final FrontendPickerSearch search = new FrontendPickerSearch(FIRST_PAGE, id -> null);

        assertThat(search.opening(GONE)).containsExactly(OPERATIONS, new FrontendOption(GONE, GONE));
    }
}
