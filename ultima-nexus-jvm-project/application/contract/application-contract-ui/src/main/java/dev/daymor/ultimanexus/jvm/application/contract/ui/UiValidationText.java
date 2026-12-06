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

/**
 * The words a form shows when a value is refused.
 *
 * <p>
 * Separate from {@link UiText} because a field's validation messages are one
 * concern — every generated form needs them together, and nothing else does.
 * Both share one key namespace through {@link UiWord}, so a translation file
 * does not care which catalogue a word came from.
 * </p>
 *
 * {@snippet :
 *
 * final String message = resolver.resolve(UiValidationText.INVALID_REQUIRED);
 * }
 *
 * @author Malcolm Rozé
 * @see    UiWord
 * @since  0.9.0
 */
public enum UiValidationText implements UiWord {

    /** Says a mandatory field has been left empty. */
    INVALID_REQUIRED("This field is required."),

    /** Says the viewer holds none of the roles a field they filled in may be written by. */
    FIELD_RESTRICTED("You are not allowed to fill in this field."),

    /** Says what was typed is the hidden value the viewer is shown for a field, not a real one. */
    FIELD_MASKED(
        "This is the hidden value you are shown, not a real one. Enter the real value or leave the field empty."),

    /**
     * Says why a form offers no way to create a record: a field every new record
     * needs can only be filled in by someone holding a role the viewer lacks. The
     * fields' labels follow it.
     */
    CREATE_RESTRICTED("You cannot create this record. Only someone with more access can fill in:"),

    /** Says what was typed into a numeric field does not parse. */
    INVALID_NUMBER("Enter a number."),

    /** Says what was typed matches none of a field's permitted values. */
    INVALID_CHOICE("Choose one of the available options."),

    /** Says a value is below the smallest one the field accepts. */
    INVALID_TOO_SMALL("That is smaller than allowed."),

    /** Says a value is above the largest one the field accepts. */
    INVALID_TOO_LARGE("That is larger than allowed."),

    /** Says a value is shorter than the field's minimum length. */
    INVALID_TOO_SHORT("That is shorter than allowed."),

    /** Says a value is longer than the field's maximum length. */
    INVALID_TOO_LONG("That is longer than allowed."),

    /** Says a value does not match the shape the field requires. */
    INVALID_FORMAT("That is not in the expected format.");

    /** The word shown when nothing is translated. */
    private final String defaultText;

    UiValidationText(final String word) {

        this.defaultText = word;
    }

    @Override
    public String text() {

        return defaultText;
    }
}
