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

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Stream;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.TextField;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendOption;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendPickerSearch;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiValidationText;

/**
 * One input of a generated form, reporting what was entered as the text the write assembly reads.
 *
 * <p>
 * A field typed as text is a text field; a to-one relationship is a searchable drop-down over the related rows the
 * viewer may read, reporting the chosen row's identifier — and nothing when none is chosen. A drop-down whose rows
 * can be searched loads one bounded page of them as the viewer types instead of holding them all.
 * </p>
 *
 * {@snippet :
 *
 * FormInput team = FormInput.of(field, "un-input-team");
 *
 * team.reload();
 *
 * team.show("42");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
interface FormInput extends Serializable {

    /**
     * Returns the input a form field is edited with.
     *
     * @param  field the form field.
     * @param  id    the input's stable DOM id.
     * @return       a drop-down when the field offers choices, a text input otherwise.
     */
    static FormInput of(final FrontendFormField<?> field, final String id) {

        final Supplier<List<FrontendOption>> options = field.options();

        final FormInput input;

        final FrontendPickerSearch search = field.search();

        if (options == null) {

            input = new TextInput(field.label(), id);
        } else if (search == null) {

            input = new ChoiceInput(field.label(), id, options);
        } else {

            input = new ChoiceInput(field.label(), id, search);
        }

        if (field.editable() && field.required()) {

            input.requireAlways();
        }
        return input;
    }

    /**
     * Returns the component to place on the form.
     *
     * @return the component.
     */
    Component component();

    /**
     * Returns what is entered.
     *
     * @return the text, empty when nothing is entered or chosen.
     */
    String value();

    /**
     * Enters a value.
     *
     * @param value the text, or the identifier of the row to choose; empty clears the input.
     */
    void show(String value);

    /**
     * Marks the input as one the viewer cannot change.
     */
    void lock();

    /**
     * Calls back whenever what is entered changes, by the viewer or by the form.
     *
     * @param listener what to run on a change.
     */
    void onChange(Runnable listener);

    /**
     * Shows or hides the input.
     *
     * @param visible whether the input is shown.
     */
    default void visible(final boolean visible) {

        component().setVisible(visible);
    }

    /**
     * Shows the required indicator.
     */
    void markRequired();

    /**
     * Hides the required indicator.
     */
    void unmarkRequired();

    /**
     * Asks for a value before the form submits: the required indicator is shown, and stays shown when a viewer's
     * restrictions would otherwise hide it.
     */
    void requireAlways();

    /**
     * Returns whether the input must hold a value before the form submits.
     *
     * @return {@code true} when a value is asked for.
     */
    boolean requiredAlways();

    /**
     * Tells whether the input holds what the form asks of it, putting the message on it when it does not. An input
     * the viewer may not fill in is not asked.
     *
     * @return {@code false} when a required value is missing.
     */
    default boolean complete() {

        if (requiredAlways() && component().isVisible() && value().isBlank()) {

            complain(VaadinText.of(UiValidationText.INVALID_REQUIRED));
            return false;
        }
        complain(null);
        return true;
    }

    /**
     * Shows or clears the message saying the input cannot be submitted as it is.
     *
     * @param message what is wrong with the input, or {@code null} to clear the message.
     */
    void complain(@Nullable String message);

    /**
     * Reads the choices again, so a drop-down offers the rows the viewer may read now; a text input has none.
     */
    default void reload() {

        // A text input has no choices to read
    }

    /**
     * A text field.
     */
    final class TextInput implements FormInput {

        /** Serialization version. */
        private static final long serialVersionUID = 1L;

        /** The component. */
        private final TextField field;

        /** Whether a value is asked for whoever fills the form in. */
        private boolean asked;

        TextInput(final String label, final String id) {

            this.field = new TextField(label);
            field.setId(id);
        }

        @Override
        @SuppressFBWarnings(
            value = "EI_EXPOSE_REP",
            justification = "The input is the handle on its component, which the form places on its layout.")
        public Component component() {

            return field;
        }

        @Override
        public String value() {

            return field.getValue();
        }

        @Override
        public void show(final String value) {

            field.setValue(value);
        }

        @Override
        public void lock() {

            field.setReadOnly(true);
        }

        @Override
        public void onChange(final Runnable listener) {

            field.addValueChangeListener(event -> listener.run());
        }

        @Override
        public void markRequired() {

            field.setRequiredIndicatorVisible(true);
        }

        @Override
        public void unmarkRequired() {

            field.setRequiredIndicatorVisible(asked);
        }

        @Override
        public void requireAlways() {

            asked = true;
            markRequired();
        }

        @Override
        public boolean requiredAlways() {

            return asked;
        }

        @Override
        public void complain(final @Nullable String message) {

            field.setErrorMessage(message);
            field.setInvalid(message != null);
        }
    }

    /**
     * A drop-down over the related rows.
     */
    final class ChoiceInput implements FormInput {

        /** Serialization version. */
        private static final long serialVersionUID = 1L;

        /** The component. */
        private final ComboBox<FrontendOption> field;

        /** Whether a value is asked for whoever fills the form in. */
        private boolean asked;

        /** Reads the rows the viewer may read; not serializable, and always supplied at construction. */
        @SuppressFBWarnings(
            value = "SE_TRANSIENT_FIELD_NOT_RESTORED",
            justification = "The choices are non-serializable and are always supplied at construction.")
        private final transient @Nullable Supplier<List<FrontendOption>> choices;

        /** Finds the rows by typing, or {@code null} for a drop-down holding every row it offers. */
        @SuppressFBWarnings(
            value = "SE_TRANSIENT_FIELD_NOT_RESTORED",
            justification = "The search is non-serializable and is always supplied at construction.")
        private final transient @Nullable FrontendPickerSearch search;

        ChoiceInput(final String label, final String id, final Supplier<List<FrontendOption>> choices) {

            this.field = new ComboBox<>(label);
            this.choices = choices;
            this.search = null;
            prepare(id);
        }

        // The drop-down asks for one bounded page of the rows matching what was typed, never for more: a row past
        // that page is reached by typing more of its label.
        ChoiceInput(final String label, final String id, final FrontendPickerSearch search) {

            this.field = new ComboBox<>(label);
            this.choices = null;
            this.search = search;
            prepare(id);
            field.setItems(query -> {

                if (query.getOffset() > 0) {

                    return Stream.empty();
                }
                return search.matches().apply(query.getFilter().orElse("")).stream();
            });
        }

        private void prepare(final String id) {

            field.setId(id);
            field.setItemLabelGenerator(FrontendOption::label);
            field.setClearButtonVisible(true);
        }

        @Override
        @SuppressFBWarnings(
            value = "EI_EXPOSE_REP",
            justification = "The input is the handle on its component, which the form places on its layout.")
        public Component component() {

            return field;
        }

        @Override
        public String value() {

            final FrontendOption chosen = field.getValue();

            if (chosen == null) {

                return "";
            }
            return chosen.id();
        }

        // A row the viewer can no longer read stays what it was rather than being dropped by saving the form.
        @Override
        public void show(final String value) {

            if (value.isEmpty()) {

                field.clear();
                return;
            }

            if (search != null) {

                field.setValue(Objects.requireNonNullElseGet(search.selected().apply(value),
                    () -> new FrontendOption(value, value)));
                return;
            }
            final List<FrontendOption> offered = new ArrayList<>(field.getListDataView().getItems().toList());
            final FrontendOption chosen = offered.stream()
                .filter(option -> option.id().equals(value))
                .findFirst()
                .orElseGet(() -> new FrontendOption(value, value));

            if (!offered.contains(chosen)) {

                offered.add(chosen);
                field.setItems(offered);
            }
            field.setValue(chosen);
        }

        @Override
        public void lock() {

            field.setReadOnly(true);
        }

        @Override
        public void onChange(final Runnable listener) {

            field.addValueChangeListener(event -> listener.run());
        }

        @Override
        public void markRequired() {

            field.setRequiredIndicatorVisible(true);
        }

        @Override
        public void unmarkRequired() {

            field.setRequiredIndicatorVisible(asked);
        }

        @Override
        public void requireAlways() {

            asked = true;
            markRequired();
        }

        @Override
        public boolean requiredAlways() {

            return asked;
        }

        @Override
        public void complain(final @Nullable String message) {

            field.setErrorMessage(message);
            field.setInvalid(message != null);
        }

        @Override
        public void reload() {

            if (search != null) {

                field.getDataProvider().refreshAll();
            } else if (choices != null) {

                field.setItems(choices.get());
            }
        }
    }
}
