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
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendChoices;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOptions;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendPickerSearch;

/**
 * A single form field: a label, an edit-population accessor, and whether it is
 * editable.
 *
 * <p>
 * A generated {@code {Entity}FormView} declares one field per editable property,
 * supplying the label and a function reading the current value from an existing
 * entity (used to populate the form when editing). The base form renders a text
 * input per field and reports the entered string values back to the generated
 * glue, which assembles the immutable request record — the base stays free of
 * any entity-specific typing, and the generated code owns the typed assembly it
 * is best placed to perform.
 * </p>
 *
 * <p>
 * A to-one relationship is a field that offers choices: the form renders a searchable
 * drop-down over them, labelled as each option says, and reports the identifier of the
 * chosen one. The choices are read each time the form is opened, so they are the rows the
 * viewer may read at that moment.
 * </p>
 *
 * <p>
 * A picker over a related entity whose label can be filtered loads its rows lazily instead: the drop-down asks for
 * one bounded page of the rows matching what was typed, and the chosen row stays chosen whatever is typed.
 * </p>
 *
 * <p>
 * A field shown with a relationship is visible only while that relationship has a value, and holds nothing, so
 * submits nothing, while it is hidden.
 * </p>
 *
 * {@snippet :
 *
 * FrontendFormField<BlogPostResponse> title = new FrontendFormField<>("title", "Title", true, BlogPostResponse::title);
 *
 * FrontendFormField<TicketResponse> team
 *     = FrontendFormField.picker("team", "Team", true, true, TicketResponse::team, teams::options);
 *
 * FrontendFormField<TicketResponse> position
 *     = new FrontendFormField<>("position", "Position", true, TicketResponse::position).shownWith("team");
 * }
 *
 * @param  <M>       the entity model type shown when editing
 * @param  name      the field name (the value key reported on submit)
 * @param  label     the human-readable label
 * @param  editable  whether the field accepts input
 * @param  value     the accessor reading the current value from an entity, for edit
 *                   population; for a picker, the identifier of the chosen row
 * @param  required  whether the form asks for a choice before it submits, as the write path refuses a missing one
 * @param  choices   the choices a picker offers, or {@code null} for a field typed as text
 * @param  shownWith the to-one relationship the field is shown with, or an empty string when it is always shown
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record FrontendFormField<M>(
    String name, String label, boolean editable, Function<M, @Nullable Object> value, boolean required,
    @Nullable FrontendChoices choices, String shownWith) {

    /**
     * Canonical constructor validating the non-null components.
     *
     * @param name      the field name
     * @param label     the human-readable label
     * @param editable  whether the field accepts input
     * @param value     the edit-population accessor
     * @param required  whether the form asks for a choice before it submits
     * @param choices   the choices a picker offers, or {@code null} for a text field
     * @param shownWith the relationship the field is shown with, empty when it is always shown
     */
    public FrontendFormField {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(shownWith, "shownWith");
    }

    /**
     * Creates a field typed as text.
     *
     * @param name     the field name
     * @param label    the human-readable label
     * @param editable whether the field accepts input
     * @param value    the edit-population accessor
     */
    public FrontendFormField(
        final String name, final String label, final boolean editable, final Function<M, @Nullable Object> value) {

        this(name, label, editable, value, false, null, "");
    }

    /**
     * Creates a field that picks a related row from the choices offered.
     *
     * @param  <M>      the entity model type shown when editing
     * @param  name     the field name
     * @param  label    the human-readable label
     * @param  editable whether the field accepts input
     * @param  required whether a choice must be made before the form submits
     * @param  related  reads the related row an entity currently has
     * @param  options  the choices, read each time the form is opened
     * @return          the field
     */
    public static <M> FrontendFormField<M> picker(
        final String name, final String label, final boolean editable, final boolean required,
        final Function<M, @Nullable Object> related, final Supplier<List<FrontendOption>> options) {

        return new FrontendFormField<>(name, label, editable, model -> FrontendOptions.idOf(related.apply(model)),
            required, FrontendChoices.listing(options), "");
    }

    /**
     * Creates a field that picks a related row by searching for it.
     *
     * {@snippet :
     *
     * FrontendFormField<TicketResponse> team
     *     = FrontendFormField.searchingPicker("team", "Team", true, true, TicketResponse::team, teams);
     * }
     *
     * @param  <M>      the entity model type shown when editing
     * @param  name     the field name
     * @param  label    the human-readable label
     * @param  editable whether the field accepts input
     * @param  required whether a choice must be made before the form submits
     * @param  related  reads the related row an entity currently has
     * @param  search   finds the rows matching what was typed, and the option of the row already chosen
     * @return          the field
     */
    public static <M> FrontendFormField<M> searchingPicker(
        final String name, final String label, final boolean editable, final boolean required,
        final Function<M, @Nullable Object> related, final FrontendPickerSearch search) {

        return new FrontendFormField<>(name, label, editable, model -> FrontendOptions.idOf(related.apply(model)),
            required, FrontendChoices.searching(search), "");
    }

    /**
     * Returns the field shown only while the named relationship has a value.
     *
     * @param  relation the to-one relationship the field is shown with.
     * @return          the field.
     */
    public FrontendFormField<M> shownWith(final String relation) {

        return new FrontendFormField<>(name, label, editable, value, required, choices, relation);
    }

    /**
     * Returns the field under another label.
     *
     * @param  translated the label to show.
     * @return            the field.
     */
    public FrontendFormField<M> labelled(final String translated) {

        return new FrontendFormField<>(name, translated, editable, value, required, choices, shownWith);
    }

    /**
     * Returns the choices a picker lists.
     *
     * @return the choices, or {@code null} for a field typed as text.
     */
    public @Nullable Supplier<List<FrontendOption>> options() {

        if (choices == null) {

            return null;
        }
        return choices.options();
    }

    /**
     * Returns how a picker finds its rows by typing.
     *
     * @return the search, or {@code null} when the field lists every choice it offers.
     */
    public @Nullable FrontendPickerSearch search() {

        if (choices == null) {

            return null;
        }
        return choices.search();
    }

    /**
     * Returns whether the field is shown only while a relationship has a value.
     *
     * @return {@code true} when the field is conditional.
     */
    public boolean conditional() {

        return !shownWith.isEmpty();
    }
}
