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

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendFacet;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendListFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the htmx list's filter model.
 *
 * <p>
 * The selection lives in the query string, so each chip must link to the same list without its value and a
 * parameter the list does not filter by must be ignored rather than narrow anything; a search typed into a long
 * filter narrows its values but never hides a chosen one, which would leave a filter nobody can see applied.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxListFiltersTest {

    /** The list's path. */
    private static final String BASE_PATH = "/ui/bulletins";

    /** The enum filter. */
    private static final String URGENCY = "urgency";

    /** The relationship filter. */
    private static final String TOPICS = "topics";

    /** A chosen urgency. */
    private static final String FLASH = "FLASH";

    /** Another chosen urgency. */
    private static final String ROUTINE = "ROUTINE";

    /** A chip's label key. */
    private static final String LABEL = "label";

    /** A chip's link key. */
    private static final String REMOVE_URL = "removeUrl";

    /** Enough topics for a search box. */
    private static final int TOPIC_COUNT = 10;

    /** The model's facet entry key. */
    private static final String OPTIONS = "options";

    @Test
    void shouldReadOnlyTheListsOwnFiltersFromTheQuery() {

        final MultiValueMap<String, String> query = new LinkedMultiValueMap<>();
        query.addAll(URGENCY, List.of(FLASH, " "));
        query.add("page", "2");

        final FrontendListFilter selection = HtmxListFilters.selectionOf(query, List.of(URGENCY, TOPICS));

        assertThat(selection.selected()).containsOnlyKeys(URGENCY);
        assertThat(selection.values(URGENCY)).containsExactly(FLASH);
    }

    @Test
    void shouldLinkEachChipToTheListWithoutItsValue() {

        final FrontendListFilter selection
            = FrontendListFilter.empty().toggled(URGENCY, FLASH).toggled(URGENCY, ROUTINE);

        final Map<String, Object> model = HtmxListFilters.model(List.of(urgencyFacet(selection)), selection, BASE_PATH,
            new LinkedMultiValueMap<>(), 2);

        assertThat(model.get(HtmxListFilters.CHIPS_KEY)).asInstanceOf(InstanceOfAssertFactories.LIST)
            .containsExactly(Map.of(LABEL, FLASH, REMOVE_URL, BASE_PATH + "?urgency=ROUTINE"),
                Map.of(LABEL, ROUTINE, REMOVE_URL, BASE_PATH + "?urgency=FLASH"));
        assertThat(model).containsEntry(HtmxListFilters.COUNT_KEY, 2)
            .containsEntry(HtmxListFilters.OPEN_KEY, false)
            .containsEntry(HtmxListFilters.RESULTS_URL_KEY, BASE_PATH + "?urgency=FLASH&urgency=ROUTINE");
    }

    @Test
    void shouldNarrowLongFilterToWhatIsTypedWhileKeepingChosenValues() {

        final List<FrontendOption> topics = IntStream.range(0, TOPIC_COUNT)
            .mapToObj(index -> new FrontendOption("t" + index, "Topic " + index))
            .toList();
        final FrontendListFilter selection = FrontendListFilter.empty().toggled(TOPICS, "t0");
        final FrontendFacet facet = new FrontendFacet(TOPICS, "ultima-nexus.field.bulletin.topics", "Topics", topics,
            selection.values(TOPICS));
        final MultiValueMap<String, String> query = new LinkedMultiValueMap<>();
        query.add(HtmxListFilters.SEARCH_PREFIX + TOPICS, "topic 7");

        final Map<String, Object> model = HtmxListFilters.model(List.of(facet), selection, BASE_PATH, query, 1);

        assertThat(model.get(HtmxListFilters.FILTERS_KEY)).asInstanceOf(InstanceOfAssertFactories.LIST)
            .singleElement()
            .extracting(entry -> ((Map<?, ?>) entry).get(OPTIONS))
            .asInstanceOf(InstanceOfAssertFactories.LIST)
            .extracting(option -> ((FrontendOption) option).id())
            .containsExactly("t0", "t7");
    }

    private static FrontendFacet urgencyFacet(final FrontendListFilter selection) {

        return new FrontendFacet(URGENCY, "ultima-nexus.field.bulletin.urgency", "Urgency",
            List.of(new FrontendOption(FLASH, FLASH), new FrontendOption(ROUTINE, ROUTINE)), selection.values(URGENCY));
    }
}
