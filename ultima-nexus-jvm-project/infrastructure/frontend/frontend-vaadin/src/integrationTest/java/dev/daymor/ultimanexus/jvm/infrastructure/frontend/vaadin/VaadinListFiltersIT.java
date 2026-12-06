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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.List;

import com.vaadin.browserless.BrowserlessTest;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendFacet;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendFilterAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendListFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the Vaadin list's filter control, in a real UI session.
 *
 * <p>
 * A choice made in the dialog must reach the rows the list reads, the button must count it once the dialog closes,
 * and the chip standing for it must take it back — each asserted by driving the components as a person would, since
 * a selection held only in the dialog would look right and narrow nothing.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    VaadinListFilters
 * @since  0.9.0
 */
class VaadinListFiltersIT extends BrowserlessTest {

    /** The one filter the fixture offers. */
    private static final String URGENCY = "urgency";

    /** The value the tests choose. */
    private static final String FLASH = "FLASH";

    /** The fixture's rows, each named after its urgency. */
    private static final List<String> ROWS = List.of(FLASH, "ROUTINE", "PRIORITY");

    /** The control under test. */
    private VaadinListFilters<String> filters;

    /** How many times the control asked the list to reload. */
    private int reloads;

    @BeforeEach
    void drawControl() {

        filters = new VaadinListFilters<>(new UrgencyFilters(), () -> {

            reloads++;
            filters.showing(filters.rows().size());
        });
        UI.getCurrent().add(filters);
    }

    @Test
    void shouldNarrowRowsAndCountTheChoiceMadeInTheDialog() {

        test(find(Button.class).id(VaadinListFilters.BUTTON_ID)).click();
        test(checkboxGroup()).selectItem(FLASH);

        assertThat(reloads).isEqualTo(1);
        assertThat(filters.rows()).containsExactly(FLASH);
        assertThat(find(Button.class).id(VaadinListFilters.BUTTON_ID).getText()).isEqualTo("Filters (1)");
        assertThat(find(Button.class).id(VaadinListFilters.RESULTS_ID).getText()).isEqualTo("Show 1 results");
    }

    @Test
    void shouldTakeTheChoiceBackWhenItsChipIsPressed() {

        test(find(Button.class).id(VaadinListFilters.BUTTON_ID)).click();
        test(checkboxGroup()).selectItem(FLASH);

        test(chips().getComponentAt(0)).click();

        assertThat(filters.rows()).containsExactlyElementsOf(ROWS);
        assertThat(find(Button.class).id(VaadinListFilters.BUTTON_ID).getText()).isEqualTo("Filters");
    }

    @SuppressWarnings("unchecked")
    private CheckboxGroup<FrontendOption> checkboxGroup() {

        return find(CheckboxGroup.class).single();
    }

    private HorizontalLayout chips() {

        return find(HorizontalLayout.class).id(VaadinListFilters.CHIPS_ID);
    }

    /**
     * Filters rows named after their urgency by the urgencies chosen.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class UrgencyFilters implements FrontendFilterAccessor<String> {

        @Override
        public List<String> findAllMatching(final FrontendListFilter filter) {

            if (filter.values(URGENCY).isEmpty()) {

                return ROWS;
            }
            return ROWS.stream().filter(filter.values(URGENCY)::contains).toList();
        }

        @Override
        public List<FrontendFacet> facets(final FrontendListFilter filter) {

            return List.of(new FrontendFacet(URGENCY, "ultima-nexus.field.bulletin.urgency", "Urgency",
                ROWS.stream().map(row -> new FrontendOption(row, row)).toList(), filter.values(URGENCY)));
        }
    }
}
