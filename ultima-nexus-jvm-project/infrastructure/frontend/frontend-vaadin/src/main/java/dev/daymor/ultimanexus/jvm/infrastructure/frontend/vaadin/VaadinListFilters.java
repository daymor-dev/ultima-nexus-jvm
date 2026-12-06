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

import java.io.Serial;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Composite;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.function.SerializableRunnable;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendFacet;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendFilterAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendListFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;

/**
 * The filter control of a generated Vaadin list: a button counting the chosen values, the chosen values as removable
 * chips above the grid, and a dialog holding every choice.
 *
 * <p>
 * The count sits on the button because it is the one thing left on screen once the dialog closes; the chips wrap
 * above the rows so what is filtering stays visible; the dialog states that a filter matches any of its chosen
 * values, adds a search box once a filter offers more than {@link FrontendFacet#SEARCH_THRESHOLD} values, and closes
 * on a button naming how many rows the selection leaves. Every change is applied at once, so that count is the real
 * one while the choices are still open.
 * </p>
 *
 * {@snippet :
 *
 * VaadinListFilters<Ticket> filters = new VaadinListFilters<>(accessor, this::refresh);
 * add(filters);
 * grid.setItems(filters.rows());
 * }
 *
 * @param  <M> the row type the list shows.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public final class VaadinListFilters<M> extends Composite<VerticalLayout> {

    /** The id of the button opening the choices. */
    public static final String BUTTON_ID = "un-filters";

    /** The id of the row of chosen values. */
    public static final String CHIPS_ID = "un-filter-chips";

    /** The id of the button closing the choices. */
    public static final String RESULTS_ID = "un-filter-results";

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The placeholder a filter word carries its number or name in. */
    private static final String PLACEHOLDER = "{0}";

    /**
     * Reads the rows a selection leaves and the filters to draw. Transient because it holds the non-serializable
     * service or client references; the list view that owns this control is always reconstructed with its accessors.
     */
    @SuppressFBWarnings(
        value = "SE_TRANSIENT_FIELD_NOT_RESTORED",
        justification = "The accessor holds non-serializable collaborators and is always supplied at construction.")
    private final transient FrontendFilterAccessor<M> accessor;

    /** Reloads the list after the selection changed. */
    private final SerializableRunnable onChange;

    /** The button opening the choices, counting the chosen values. */
    private final Button button = new Button();

    /** The chosen values, wrapping above the grid. */
    private final HorizontalLayout chips = new HorizontalLayout();

    /** The dialog holding every choice. */
    private final Dialog dialog = new Dialog();

    /** The button closing the dialog, naming how many rows the selection leaves. */
    private final Button results = new Button();

    /** What the list is narrowed to. */
    private FrontendListFilter selection = FrontendListFilter.empty();

    /**
     * Builds the control.
     *
     * @param filterAccessor reads the rows a selection leaves and the filters to draw.
     * @param reload         reloads the list after the selection changed.
     */
    public VaadinListFilters(final FrontendFilterAccessor<M> filterAccessor, final SerializableRunnable reload) {

        super();
        this.accessor = filterAccessor;
        this.onChange = reload;
        button.setId(BUTTON_ID);
        button.addClickListener(event -> open());
        chips.setId(CHIPS_ID);
        chips.setWrap(true);
        results.setId(RESULTS_ID);
        results.addClickListener(event -> dialog.close());
        getContent().setPadding(false);
        getContent().add(button, chips);
        showing(0);
    }

    /**
     * Returns the rows the current selection leaves.
     *
     * @return the rows.
     */
    public List<M> rows() {

        return accessor.findAllMatching(selection);
    }

    /**
     * Redraws the count, the chips and the dialog's result count after the list reloaded.
     *
     * @param resultCount how many rows the selection left.
     */
    public void showing(final int resultCount) {

        final int active = selection.count();

        if (active == 0) {

            button.setText(VaadinText.of(UiText.FILTERS));
        } else {

            button.setText(VaadinText.of(UiText.FILTERS_ACTIVE).replace(PLACEHOLDER, String.valueOf(active)));
        }
        results.setText(VaadinText.of(UiText.FILTER_SHOW_RESULTS).replace(PLACEHOLDER, String.valueOf(resultCount)));
        chips.removeAll();

        for (final FrontendFacet facet: accessor.facets(selection)) {

            for (final FrontendOption option: facet.chosen()) {

                chips.add(chip(facet.key(), option));
            }
        }

        if (active > 0) {

            chips.add(new Button(VaadinText.of(UiText.FILTER_CLEAR_ALL), event -> clear()));
        }
        chips.setVisible(active > 0);
    }

    private Button chip(final String facet, final FrontendOption option) {

        final Button chip = new Button(option.label() + " ×", event -> choose(facet, option.id()));
        chip.getElement()
            .setAttribute("aria-label", VaadinText.of(UiText.FILTER_REMOVE).replace(PLACEHOLDER, option.label()));
        return chip;
    }

    private void open() {

        final VerticalLayout content = new VerticalLayout(new Paragraph(VaadinText.of(UiText.FILTER_ANY)));

        for (final FrontendFacet facet: accessor.facets(selection)) {

            content.add(section(facet));
        }
        content.add(new Button(VaadinText.of(UiText.FILTER_CLEAR_ALL), event -> {

            clear();
            dialog.close();
        }), results);
        dialog.removeAll();
        dialog.add(content);
        dialog.open();
    }

    private Component section(final FrontendFacet facet) {

        final CheckboxGroup<FrontendOption> group
            = new CheckboxGroup<>(VaadinText.resolve(facet.labelKey(), facet.label()));
        group.setItemLabelGenerator(FrontendOption::label);
        group.setItems(facet.options());
        group.setValue(new LinkedHashSet<>(facet.chosen()));
        group.addValueChangeListener(event -> {

            if (event.isFromClient()) {

                select(facet.key(), event.getValue());
            }
        });

        if (!facet.searchable()) {

            return group;
        }
        final TextField search = new TextField();
        search.setPlaceholder(VaadinText.of(UiText.FILTER_SEARCH));
        search.setAriaLabel(VaadinText.of(UiText.FILTER_SEARCH));
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.addValueChangeListener(event -> {

            final String needle = event.getValue().trim().toLowerCase(Locale.ROOT);
            final Set<FrontendOption> chosen = group.getValue();
            group.setItems(facet.options()
                .stream()
                .filter(option -> needle.isEmpty()
                    || chosen.contains(option)
                    || option.label().toLowerCase(Locale.ROOT).contains(needle))
                .toList());
            group.setValue(chosen);
        });
        return new VerticalLayout(search, group);
    }

    private void select(final String facet, final Set<FrontendOption> chosen) {

        final Map<String, Set<String>> next = new LinkedHashMap<>(selection.selected());
        final Set<String> ids = new LinkedHashSet<>();

        for (final FrontendOption option: chosen) {

            ids.add(option.id());
        }
        next.put(facet, ids);
        selection = new FrontendListFilter(next);
        onChange.run();
    }

    private void choose(final String facet, final String value) {

        selection = selection.toggled(facet, value);
        onChange.run();
    }

    private void clear() {

        selection = FrontendListFilter.empty();
        onChange.run();
    }
}
