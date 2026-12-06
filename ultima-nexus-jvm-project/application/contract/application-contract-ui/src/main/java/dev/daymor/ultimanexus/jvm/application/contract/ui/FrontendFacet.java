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
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * One filter a generated list offers, as a renderer draws it: its label, the values a person may choose, and which
 * are chosen.
 *
 * {@snippet :
 *
 * FrontendFacet severity = new FrontendFacet("severity", "ultima-nexus.field.ticket.severity", "Severity",
 *     List.of(new FrontendOption("CRITICAL", "CRITICAL")), Set.of("CRITICAL"));
 * }
 *
 * @param  key      identifies the filter in a selection — the field's name.
 * @param  labelKey the bundle key the label is translated under.
 * @param  label    the label shown when nothing is translated.
 * @param  options  the values a person may choose, in the order shown.
 * @param  selected the identifiers of the chosen values.
 * @author          Malcolm Rozé
 * @see             FrontendFilterAccessor
 * @since           0.9.0
 */
public record FrontendFacet(
    String key, String labelKey, String label, List<FrontendOption> options, Set<String> selected) {

    /** How many values a filter offers before a renderer adds a search box: past this, scanning is the slower way. */
    public static final int SEARCH_THRESHOLD = 8;

    /**
     * Canonical constructor copying both collections.
     *
     * @param key      the filter's key.
     * @param labelKey the label's bundle key.
     * @param label    the label.
     * @param options  the values offered.
     * @param selected the chosen identifiers.
     */
    public FrontendFacet {

        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(labelKey, "labelKey");
        Objects.requireNonNull(label, "label");
        options = List.copyOf(options);
        selected = Collections.unmodifiableSet(new LinkedHashSet<>(selected));
    }

    /**
     * Returns whether the filter offers enough values to warrant a search box.
     *
     * @return {@code true} past {@link #SEARCH_THRESHOLD} values.
     */
    public boolean searchable() {

        return options.size() > SEARCH_THRESHOLD;
    }

    /**
     * Returns the chosen values as options, so they can be shown as removable chips with their labels.
     *
     * @return the chosen options, in the order offered; a chosen identifier no longer offered is shown as itself.
     */
    public List<FrontendOption> chosen() {

        final List<FrontendOption> chosen = new ArrayList<>();
        final Set<String> unmatched = new LinkedHashSet<>(selected);

        for (final FrontendOption option: options) {

            if (unmatched.remove(option.id())) {

                chosen.add(option);
            }
        }

        for (final String id: unmatched) {

            chosen.add(new FrontendOption(id, id));
        }
        return List.copyOf(chosen);
    }
}
