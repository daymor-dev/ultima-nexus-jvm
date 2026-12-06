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
import java.util.Objects;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

/**
 * How a to-one picker finds its rows by typing, when the related entity's label can be filtered.
 *
 * <p>
 * A drop-down that lists every related row either hides the rows past a cap or is unusable once there are many. A
 * picker that searches asks the related entity for one bounded page of the rows whose label matches what the viewer
 * typed, through that entity's own read, so ownership and read scope still apply. The row a form already holds is
 * looked up on its own, so it stays chosen whatever the search matches.
 * </p>
 *
 * {@snippet :
 *
 * FrontendPickerSearch teams = new FrontendPickerSearch(pickers::teamMatches, pickers::teamOption);
 *
 * List<FrontendOption> found = teams.matches().apply("ops");
 * }
 *
 * @param  matches  one bounded page of the options whose label matches a term; every row up to the bound for a blank
 *                  term.
 * @param  selected the option of the row an identifier names, or {@code null} when the viewer may not read it.
 * @author          Malcolm Rozé
 * @see             FrontendPicker
 * @since           0.9.0
 */
public record FrontendPickerSearch(
    Function<String, List<FrontendOption>> matches, Function<String, @Nullable FrontendOption> selected) {

    /**
     * Canonical constructor rejecting absent parts.
     *
     * @param matches  finds the options matching a term.
     * @param selected finds the option of an identifier.
     */
    public FrontendPickerSearch {

        Objects.requireNonNull(matches, "matches");
        Objects.requireNonNull(selected, "selected");
    }

    /**
     * Returns the options to offer when the form opens: the first page of matches, with the chosen row among them.
     *
     * {@snippet :
     *
     * List<FrontendOption> offered = teams.opening("42"); // the first page, and the team 42
     * }
     *
     * @param  chosen the identifier of the row the form starts on, empty when none.
     * @return        the options; a chosen row the viewer may not read is offered labelled by its identifier.
     */
    public List<FrontendOption> opening(final String chosen) {

        final List<FrontendOption> page = matches.apply("");

        if (chosen.isEmpty() || page.stream().anyMatch(option -> option.id().equals(chosen))) {

            return page;
        }
        final FrontendOption kept = selected.apply(chosen);
        final List<FrontendOption> offered = new ArrayList<>(page);
        offered.add(Objects.requireNonNullElseGet(kept, () -> new FrontendOption(chosen, chosen)));
        return List.copyOf(offered);
    }
}
