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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendDataAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendFacet;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendListFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;

/**
 * The filters of a generated htmx list: the selection read from the query string, the rows it leaves, and the model
 * the shared list template draws the filter control from.
 *
 * <p>
 * The selection lives in the query string — {@code ?severity=CRITICAL&team=…} — so every filtered list is a link that
 * can be shared, bookmarked and reloaded, and each chip removing one value is a plain link to the same list without
 * it. The panel holding the choices stays open while a person picks, through the {@link #OPEN} parameter, and closes
 * on the link naming how many rows the selection leaves.
 * </p>
 *
 * {@snippet :
 *
 * FrontendListFilter selection = HtmxListFilters.selectionOf(query, List.of("severity", "team"));
 * FrontendDataAccessor<Ticket, UUID> rows = HtmxListFilters.narrowed(accessor, filters.findAllMatching(selection));
 * model.addAllAttributes(
 *     HtmxListFilters.model(filters.facets(selection), selection, "/ui/tickets", query, rows.findAll().size()));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HtmxListFilters {

    /** The query parameter keeping the filter panel open while a person picks. */
    public static final String OPEN = "open";

    /** The model key of the filters the template draws. */
    public static final String FILTERS_KEY = "unFilters";

    /** The model key of the number of chosen values. */
    public static final String COUNT_KEY = "unFilterCount";

    /** The model key of the chips removing one chosen value each. */
    public static final String CHIPS_KEY = "unFilterChips";

    /** The model key of whether the panel is open. */
    public static final String OPEN_KEY = "unFilterOpen";

    /** The model key of how many rows the selection leaves. */
    public static final String RESULT_COUNT_KEY = "unFilterResultCount";

    /** The model key of the link closing the panel on the current selection. */
    public static final String RESULTS_URL_KEY = "unFilterResultsUrl";

    /** The prefix of the query parameter narrowing one filter's values to those matching what is typed. */
    public static final String SEARCH_PREFIX = "search-";

    /** The model key of the list's base path, which clears every filter. */
    public static final String CLEAR_URL_KEY = "unFilterClearUrl";

    private HtmxListFilters() {

        // Not instantiable
    }

    /**
     * Reads the selection from the query string, keeping only the list's own filters.
     *
     * @param  query the request's query parameters.
     * @param  keys  the keys of the filters the list offers.
     * @return       the selection.
     */
    public static FrontendListFilter selectionOf(final MultiValueMap<String, String> query, final List<String> keys) {

        final Map<String, Set<String>> selected = new LinkedHashMap<>();

        for (final String key: keys) {

            final List<String> values = query.get(key);

            if (values != null) {

                selected.put(key, nonBlank(values));
            }
        }
        return new FrontendListFilter(selected);
    }

    /**
     * Returns an accessor answering the list's read with the rows the selection leaves, and every other operation
     * through the entity's own accessor.
     *
     * @param  <M>      the row type.
     * @param  <I>      the identifier type.
     * @param  accessor the entity's own accessor.
     * @param  matching the rows the selection leaves.
     * @return          the narrowed accessor.
     */
    public static <
        M, I> FrontendDataAccessor<M, I> narrowed(final FrontendDataAccessor<M, I> accessor, final List<M> matching) {

        return new Narrowed<>(accessor, List.copyOf(matching));
    }

    /**
     * Builds the model the list template draws the filter control from.
     *
     * <p>
     * A filter offering more than {@link FrontendFacet#SEARCH_THRESHOLD} values is drawn with a search box; what was
     * typed in it arrives as {@code search-<filter>} and narrows that filter's values, always keeping the chosen ones.
     * The search runs on the server because the default content security policy allows no inline script.
     * </p>
     *
     * @param  facets      the filters, each with its values and which are chosen.
     * @param  selection   the current selection.
     * @param  basePath    the list's path.
     * @param  query       the request's query parameters, carrying whether the panel is open and each search.
     * @param  resultCount how many rows the selection leaves.
     * @return             the model attributes.
     */
    public static Map<String, Object> model(
        final List<FrontendFacet> facets, final FrontendListFilter selection, final String basePath,
        final MultiValueMap<String, String> query, final int resultCount) {

        final List<Map<String, Object>> chips = new ArrayList<>();

        for (final FrontendFacet facet: facets) {

            for (final FrontendOption option: facet.chosen()) {

                chips.add(Map.of("label", option.label(), "removeUrl",
                    urlOf(basePath, selection.toggled(facet.key(), option.id()))));
            }
        }
        final Map<String, Object> model = new LinkedHashMap<>();
        model.put(FILTERS_KEY, facets.stream().map(facet -> searched(facet, query)).toList());
        model.put(COUNT_KEY, selection.count());
        model.put(CHIPS_KEY, chips);
        model.put(OPEN_KEY, query.containsKey(OPEN));
        model.put(RESULT_COUNT_KEY, resultCount);
        model.put(RESULTS_URL_KEY, urlOf(basePath, selection));
        model.put(CLEAR_URL_KEY, basePath);
        return model;
    }

    private static String urlOf(final String basePath, final FrontendListFilter selection) {

        final UriComponentsBuilder uri = UriComponentsBuilder.fromPath(basePath);

        for (final Map.Entry<String, Set<String>> entry: selection.selected().entrySet()) {

            uri.queryParam(entry.getKey(), entry.getValue().toArray());
        }
        return uri.encode().build().toUriString();
    }

    private static Map<String, Object> searched(final FrontendFacet facet, final MultiValueMap<String, String> query) {

        final String typed = query.getFirst(SEARCH_PREFIX + facet.key());
        String term = "";

        if (typed != null) {

            term = typed.trim();
        }
        final boolean searching = !term.isEmpty();
        final String needle = term.toLowerCase(Locale.ROOT);
        final List<FrontendOption> shown = facet.options()
            .stream()
            .filter(option -> !searching
                || facet.selected().contains(option.id())
                || option.label().toLowerCase(Locale.ROOT).contains(needle))
            .toList();
        final Map<String, Object> view = new LinkedHashMap<>();
        view.put("facet", facet);
        view.put("options", shown);
        view.put("search", term);
        view.put("searchParameter", SEARCH_PREFIX + facet.key());
        return view;
    }

    private static Set<String> nonBlank(final List<String> values) {

        final Set<String> kept = new LinkedHashSet<>();

        for (final String value: values) {

            if (value != null && !value.isBlank()) {

                kept.add(value);
            }
        }
        return kept;
    }

    /**
     * An accessor whose read answers with the rows a selection leaves.
     *
     * @param  <M>      the row type.
     * @param  <I>      the identifier type.
     * @param  accessor the entity's own accessor, answering every other operation.
     * @param  matching the rows the selection leaves.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    private record Narrowed<M, I>(FrontendDataAccessor<M, I> accessor, List<M> matching)
        implements FrontendDataAccessor<M, I> {

        @Override
        public List<M> findAll() {

            return matching;
        }

        @Override
        public @Nullable M findById(final I id) {

            return accessor.findById(id);
        }

        @Override
        public void deleteById(final I id) {

            accessor.deleteById(id);
        }

        @Override
        public @Nullable I idOf(final M model) {

            return accessor.idOf(model);
        }
    }
}
