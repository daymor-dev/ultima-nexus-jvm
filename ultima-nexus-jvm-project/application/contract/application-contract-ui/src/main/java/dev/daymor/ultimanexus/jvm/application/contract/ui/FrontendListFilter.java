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

import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * What a generated list is narrowed to: for each filter, the identifiers of the values chosen.
 *
 * <p>
 * A row matches when it matches any of the values chosen in a filter, and every filter at once. The selection is
 * immutable: choosing or removing a value returns a new one, so a page can keep the selection it rendered while
 * building the links that change it.
 * </p>
 *
 * {@snippet :
 *
 * FrontendListFilter filter = FrontendListFilter.empty().toggled("severity", "CRITICAL").toggled("team", teamId);
 *
 * int active = filter.count(); // 2
 * }
 *
 * @param  selected the chosen value identifiers, keyed by filter; a filter with no chosen value is absent.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record FrontendListFilter(Map<String, Set<String>> selected) implements Serializable {

    /** A selection with no value chosen. */
    private static final FrontendListFilter EMPTY = new FrontendListFilter(Map.of());

    /**
     * Canonical constructor copying the selection, dropping filters with no chosen value and keeping the order the
     * values were chosen in.
     *
     * @param selected the chosen value identifiers, keyed by filter.
     */
    public FrontendListFilter {

        final Map<String, Set<String>> copy = new LinkedHashMap<>();

        for (final Map.Entry<String, Set<String>> entry: selected.entrySet()) {

            if (!entry.getValue().isEmpty()) {

                copy.put(entry.getKey(), frozen(entry.getValue()));
            }
        }
        selected = Collections.unmodifiableMap(copy);
    }

    private static Set<String> frozen(final Set<String> values) {

        return Collections.unmodifiableSet(new LinkedHashSet<>(values));
    }

    /**
     * Returns the selection with no value chosen.
     *
     * @return the empty selection.
     */
    public static FrontendListFilter empty() {

        return EMPTY;
    }

    /**
     * Returns the values chosen in one filter.
     *
     * @param  facet the filter's key.
     * @return       the chosen value identifiers, empty when none is chosen.
     */
    public Set<String> values(final String facet) {

        return selected.getOrDefault(facet, Set.of());
    }

    /**
     * Returns how many values are chosen, across every filter — what the filter control counts.
     *
     * @return the number of chosen values.
     */
    public int count() {

        return selected.values().stream().mapToInt(Set::size).sum();
    }

    /**
     * Returns whether no value is chosen.
     *
     * @return {@code true} when the list is not narrowed.
     */
    public boolean isEmpty() {

        return selected.isEmpty();
    }

    /**
     * Returns this selection with the value chosen, or removed when it already was.
     *
     * @param  facet the filter's key.
     * @param  value the value's identifier.
     * @return       the new selection.
     */
    public FrontendListFilter toggled(final String facet, final String value) {

        final Map<String, Set<String>> next = new LinkedHashMap<>(selected);
        final Set<String> values = new LinkedHashSet<>(values(facet));

        if (!values.remove(value)) {

            values.add(value);
        }
        next.put(facet, values);
        return new FrontendListFilter(next);
    }
}
