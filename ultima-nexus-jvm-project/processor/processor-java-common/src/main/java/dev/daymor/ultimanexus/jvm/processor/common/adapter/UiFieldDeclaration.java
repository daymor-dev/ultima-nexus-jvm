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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldPresentation;

/**
 * One field's {@code @UiField} declaration, as read from the source.
 *
 * <p>
 * Read from the source rather than from the property's annotations, because the framework's own annotations are not
 * carried onto a property's annotation list — they would otherwise be copied onto every generated type.
 * </p>
 *
 * {@snippet :
 *
 * UiFieldDeclaration declared = new UiFieldDeclaration("Position in {0}", "album", "");
 *
 * FieldPresentation presentation = declared.presentation();
 * }
 *
 * @param  label       the declared label, or an empty string for the derived one.
 * @param  shownWith   the to-one relationship the field is shown with, or an empty string.
 * @param  optionLabel on a relationship, the related property naming a row, or an empty string.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record UiFieldDeclaration(String label, String shownWith, String optionLabel) {

    /** The declaration of a field without {@code @UiField}. */
    public static final UiFieldDeclaration NONE = new UiFieldDeclaration("", "", "");

    /**
     * Canonical constructor rejecting absent members.
     *
     * @param label       the declared label.
     * @param shownWith   the relationship the field is shown with.
     * @param optionLabel the related property naming a row.
     */
    public UiFieldDeclaration {

        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(shownWith, "shownWith");
        Objects.requireNonNull(optionLabel, "optionLabel");
    }

    /**
     * The label the lists and details show the field under.
     *
     * <p>
     * A label naming the chosen row is the form's alone: a list column or a detail row has no single chosen row to
     * name, so they keep the derived label.
     * </p>
     *
     * @param  derived the label derived from the property name.
     * @return         the declared label when it names no row, otherwise the derived one.
     */
    public String labelOr(final String derived) {

        if (label.isEmpty() || label.contains(FieldPresentation.CHOSEN_ROW)) {

            return derived;
        }
        return label;
    }

    /**
     * How the field is presented beyond its value.
     *
     * @return the presentation.
     */
    public FieldPresentation presentation() {

        String contextLabel = "";

        if (label.contains(FieldPresentation.CHOSEN_ROW)) {

            contextLabel = label;
        }
        return new FieldPresentation(shownWith, optionLabel, contextLabel);
    }
}
