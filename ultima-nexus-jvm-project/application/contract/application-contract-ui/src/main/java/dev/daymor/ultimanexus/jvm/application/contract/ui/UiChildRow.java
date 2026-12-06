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

import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One row of an ordered-children editor: a child, or a child about to be added, as the text its inputs carry.
 *
 * <p>
 * A child already stored carries its identifier; a new one carries none. The values are text, keyed by the
 * {@linkplain UiChildField#name() property name}, and are turned into the property's type when the list is saved. A
 * row's place in the list is its order.
 * </p>
 *
 * {@snippet :
 *
 * UiChildRow existing = new UiChildRow("a1", Map.of("title", "Dune"));
 *
 * UiChildRow added = UiChildRow.added(Map.of("title", "Emma"));
 * }
 *
 * @param  id     the stored child's identifier as text, or {@code null} for a child not stored yet.
 * @param  values the text of each input, by property name.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record UiChildRow(@Nullable String id, Map<String, String> values) {

    /**
     * Canonical constructor copying the values.
     *
     * @param id     the identifier, or {@code null}.
     * @param values the inputs' text.
     */
    public UiChildRow {

        Objects.requireNonNull(values, "values");
        values = Map.copyOf(values);
    }

    /**
     * Creates a row for a child not stored yet.
     *
     * @param  values the inputs' text.
     * @return        the row.
     */
    public static UiChildRow added(final Map<String, String> values) {

        return new UiChildRow(null, values);
    }

    /**
     * Returns whether the row carries no identifier and no text, which is what an added row left untouched is.
     *
     * @return {@code true} when there is nothing to store.
     */
    public boolean isBlank() {

        return id == null && values.values().stream().allMatch(String::isBlank);
    }

    /**
     * Returns the text of one input.
     *
     * @param  field the property name.
     * @return       the text, empty when the row carries none.
     */
    public String text(final String field) {

        return values.getOrDefault(field, "");
    }
}
