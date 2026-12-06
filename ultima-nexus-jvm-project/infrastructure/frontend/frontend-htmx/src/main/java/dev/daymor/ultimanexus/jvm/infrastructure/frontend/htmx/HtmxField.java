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
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendChoices;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOptions;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendPickerSearch;

/**
 * A single htmx form field: a name, a label, whether it is editable, and a
 * value accessor for edit population.
 *
 * <p>
 * A generated {@code {Entity}HtmxController} declares one field per editable
 * property. The base controller reads these to build the form model handed to
 * the shared Thymeleaf form fragment, which renders a labelled input per field.
 * A to-one relationship is a field that offers choices: the fragment renders a
 * drop-down over them, each shown by its label, and the form submits the
 * identifier of the chosen one. The choices are read each time the form is
 * rendered, so they are the rows the viewer may read at that moment.
 * </p>
 *
 * <p>
 * A picker over a related entity whose label can be filtered searches instead: the form offers one bounded page of
 * rows with a search box above the drop-down, which asks the server for the rows matching what was typed, and the
 * chosen row stays offered whatever the search matches.
 * </p>
 *
 * <p>
 * A field shown with a relationship is rendered only once that relationship has a value: choosing one fetches the
 * field from the server, and choosing none takes it out of the form, so nothing is submitted for it.
 * </p>
 *
 * {@snippet :
 *
 * HtmxField<BlogPostResponse> title = new HtmxField<>("title", "Title", true, BlogPostResponse::title);
 *
 * HtmxField<TicketResponse> team = HtmxField.picker("team", "Team", true, true, TicketResponse::team, teams::options);
 *
 * HtmxField<TicketResponse> position
 *     = new HtmxField<>("position", "Position", true, TicketResponse::position).shownWith("team");
 * }
 *
 * @param  <M>       the entity model type shown when editing
 * @param  name      the field name (the request-parameter key on submit)
 * @param  label     the human-readable label
 * @param  editable  whether the field accepts input
 * @param  value     the accessor reading the current value from an entity; for a
 *                   picker, the identifier of the chosen row
 * @param  required  whether the form asks for a choice before it submits, as the write path refuses a missing one
 * @param  choices   the choices a picker offers, or {@code null} for a field typed as text
 * @param  shownWith the to-one relationship the field is shown with, or an empty string when it is always shown
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record HtmxField<M>(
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
    public HtmxField {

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
    public HtmxField(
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
     * @param  options  the choices, read each time the form is rendered
     * @return          the field
     */
    public static <M> HtmxField<M> picker(
        final String name, final String label, final boolean editable, final boolean required,
        final Function<M, @Nullable Object> related, final Supplier<List<FrontendOption>> options) {

        return new HtmxField<>(name, label, editable, model -> FrontendOptions.idOf(related.apply(model)), required,
            FrontendChoices.listing(options), "");
    }

    /**
     * Creates a field that picks a related row by searching for it.
     *
     * {@snippet :
     *
     * HtmxField<TicketResponse> team = HtmxField.searchingPicker("team", "Team", true, true, TicketResponse::team, s);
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
    public static <M> HtmxField<M> searchingPicker(
        final String name, final String label, final boolean editable, final boolean required,
        final Function<M, @Nullable Object> related, final FrontendPickerSearch search) {

        return new HtmxField<>(name, label, editable, model -> FrontendOptions.idOf(related.apply(model)), required,
            FrontendChoices.searching(search), "");
    }

    /**
     * Returns the field shown only once the named relationship has a value.
     *
     * @param  relation the to-one relationship the field is shown with.
     * @return          the field.
     */
    public HtmxField<M> shownWith(final String relation) {

        return new HtmxField<>(name, label, editable, value, required, choices, relation);
    }

    /**
     * Returns the field under another label.
     *
     * @param  translated the label to show.
     * @return            the field.
     */
    public HtmxField<M> labelled(final String translated) {

        return new HtmxField<>(name, translated, editable, value, required, choices, shownWith);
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
     * Returns whether the field is shown only once a relationship has a value.
     *
     * @return {@code true} when the field is conditional.
     */
    public boolean conditional() {

        return !shownWith.isEmpty();
    }
}
