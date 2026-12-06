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

package dev.daymor.ultimanexus.kmp.frontend

/**
 * Why one form field is not yet acceptable.
 *
 * A form is edited character by character, so these describe an ordinary intermediate state rather than a fault: a
 * half-typed number is [NOT_A_NUMBER] until the last digit arrives. Rendering them is a screen's decision — the
 * generated default shows them under the field once the field has been touched.
 *
 * Each carries the sentence that explains it, so every screen — generated or hand-written — words the same error the
 * same way and is translated once:
 * ```kotlin
 * form.errors["title"]?.let { error -> Text(text = uiText(error.message)) }
 * ```
 *
 * @property message the sentence a screen shows for this error, in the catalogue the application translates.
 */
public enum class FieldError(public val message: UiText) {

    /** The field is mandatory on the write path and is currently empty. */
    REQUIRED(UiText.INVALID_REQUIRED),

    /** The field is numeric and what was typed does not parse as its type. */
    NOT_A_NUMBER(UiText.INVALID_NUMBER),

    /** The field is an enum and what was typed matches none of its constants. */
    NOT_A_CHOICE(UiText.INVALID_CHOICE),

    /** The value parses, and is below the smallest one the field accepts. */
    TOO_SMALL(UiText.INVALID_TOO_SMALL),

    /** The value parses, and is above the largest one the field accepts. */
    TOO_LARGE(UiText.INVALID_TOO_LARGE),

    /** The text is shorter than the field's declared minimum length. */
    TOO_SHORT(UiText.INVALID_TOO_SHORT),

    /** The text is longer than the field's declared maximum length. */
    TOO_LONG(UiText.INVALID_TOO_LONG),

    /** The text does not match the pattern the field declares. */
    BAD_FORMAT(UiText.INVALID_FORMAT),
}
