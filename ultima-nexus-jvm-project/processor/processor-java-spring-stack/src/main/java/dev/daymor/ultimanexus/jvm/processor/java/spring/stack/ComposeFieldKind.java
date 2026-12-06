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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;

/**
 * How one frontend field is entered and turned back into its declared type.
 *
 * <p>
 * A form collects text: an HTML input and a Compose text field both hand back a
 * {@code String}, whatever the property was declared as. This is the Kotlin
 * peer of the coercion the in-process renderers apply on the write path —
 * choosing the control a field is edited with, and the expression that parses
 * what was typed back into the request DTO's type.
 * </p>
 *
 * <p>
 * Parsing is deliberately lenient: {@code toIntOrNull()} rather than
 * {@code toInt()}, and a lookup that tolerates an unmatched enum name. A form
 * is edited character by character, so a half-typed number is an ordinary
 * intermediate state and must not throw — it simply is not a valid value yet,
 * which is what {@link ComposeFieldKind#BOOLEAN} avoids entirely by using a
 * switch.
 * </p>
 *
 * {@snippet :
 *
 * ComposeFieldKind kind = ComposeFieldKind.of(field);
 *
 * String parsed = kind.parseExpression(field, "form.quantity");
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeScreenGenerator
 * @since  0.9.0
 */
enum ComposeFieldKind {

    /** A checkbox; the form holds the value as a {@code Boolean}. */
    BOOLEAN,

    /** A dropdown of the enum's constants; the form holds the constant's name. */
    ENUM,

    /** A numeric text field; the form holds the typed text. */
    NUMBER,

    /**
     * A dropdown over the related entity's records; the form holds the chosen record's id.
     *
     * <p>
     * A to-one relationship cannot be a text box: the value is another record's identity, so the
     * control is a choice between the records that exist. The form holds the id as text, which is
     * both what the picker selects and what the request DTO carries — the related object itself is
     * never submitted.
     * </p>
     */
    PICKER,

    /** A plain text field; the form holds the text as it was typed. */
    TEXT;

    /** The Kotlin {@code Boolean} spelling. */
    private static final String KOTLIN_BOOLEAN = "Boolean";

    /** The Kotlin string type, which a displayed value needs no conversion from. */
    private static final String KOTLIN_STRING = "String";

    /**
     * The type a picker's parsed accessor yields.
     *
     * <p>
     * The request DTO carries a relationship as a reference holding the target's id, not as the
     * target itself and not as a bare string: the client must not have to construct a whole related
     * object to name one.
     * </p>
     */
    private static final String PICKER_PARSED_TYPE = "KmpReference?";

    /** The Kotlin {@code Double} spelling. */
    private static final String KOTLIN_DOUBLE = "Double";

    /** The Kotlin {@code Float} spelling. */
    private static final String KOTLIN_FLOAT = "Float";

    /**
     * The numeric Kotlin types a form parses leniently.
     *
     * <p>
     * Spelled as {@link KotlinTypeNames#render(com.squareup.javapoet.TypeName)}
     * writes them — unqualified, because Kotlin imports {@code kotlin.*} into
     * every file. A qualified spelling here matches nothing, and the silent
     * result is a numeric field rendered as plain text.
     * </p>
     */
    private static final String[] NUMERIC = {
        "Int", "Long", "Short", "Byte", KOTLIN_DOUBLE, KOTLIN_FLOAT
    };

    /**
     * Resolves how a field is entered.
     *
     * @param  field the frontend field.
     * @return       the control and parsing this field needs.
     */
    static ComposeFieldKind of(final FrontendFieldModel field) {

        // Checked before the type, because a to-one field's type is the related ENTITY: read as a
        // type it is neither boolean nor numeric, so it would fall through to a text box holding
        // whatever was typed and submit it as the relationship.
        if (field.link().toOne()) {

            return PICKER;
        }

        if (field.isEnum()) {

            return ENUM;
        }
        return ofType(KotlinTypeNames.render(field.type()));
    }

    /**
     * Renders the expression displaying the field of the row a screen iterates
     * over (its {@code item}), an absent value as nothing.
     *
     * <p>
     * {@code toString()} on a null reference yields the text {@code null},
     * which a reader would then see, so absence renders as the empty string. A
     * value that already is a string is shown as it is: converting it again
     * compiles, and the Kotlin compiler warns about every such call in every
     * generated screen.
     * </p>
     *
     * @param  field the displayed field.
     * @return       the Kotlin expression yielding the text to show.
     */
    static String itemDisplay(final FrontendFieldModel field) {

        final String source = "item." + field.name();

        if (of(field) == TEXT && KOTLIN_STRING.equals(KotlinTypeNames.render(field.type()))) {

            return "(" + source + " ?: \"\")";
        }
        return "(" + source + "?.toString() ?: \"\")";
    }

    private static ComposeFieldKind ofType(final String rendered) {

        if (KOTLIN_BOOLEAN.equals(rendered)) {

            return BOOLEAN;
        }
        return numericOrText(rendered);
    }

    private static ComposeFieldKind numericOrText(final String rendered) {

        for (final String numeric: NUMERIC) {

            if (numeric.equals(rendered)) {

                return NUMBER;
            }
        }
        return TEXT;
    }

    /**
     * Returns the Kotlin type the form state holds this field as.
     *
     * <p>
     * Text and numbers are both held as the text that was typed, so a partially
     * entered value survives a recomposition. A boolean has no intermediate
     * state and is held as itself.
     * </p>
     *
     * @return the Kotlin type of the form-state property.
     */
    String formType() {

        if (this == BOOLEAN) {

            return KOTLIN_BOOLEAN;
        }
        return KotlinTypeNames.STRING;
    }

    /**
     * Returns the initial value of the form-state property.
     *
     * @return the Kotlin literal the form starts at.
     */
    String initialValue() {

        if (this == BOOLEAN) {

            return "false";
        }
        return "\"\"";
    }

    /**
     * Renders the expression turning what the form holds back into the request
     * DTO's declared type.
     *
     * @param  field  the frontend field.
     * @param  source the expression yielding the form's current value.
     * @return        the Kotlin expression yielding the typed value.
     */
    String parseExpression(final FrontendFieldModel field, final String source) {

        return switch (this) {

            case BOOLEAN -> source;
            case ENUM -> enumParse(field, source);
            case NUMBER -> source + '.' + numericParse(field);
            // Wrapped in the reference the request DTO declares, absent rather than blank when
            // nothing is selected: an empty string is not an identifier, and submitting one would
            // ask the server to resolve a row named "".
            case PICKER -> source + ".ifBlank { null }?.let { KmpReference(it) }";
            case TEXT -> source;
        };
    }

    /**
     * Renders the expression turning a loaded row's value back into what the
     * form holds for this field — the inverse of
     * {@link #parseExpression(FrontendFieldModel, String)}.
     *
     * <p>
     * Editing seeds the form from a stored row, and the row's typed, nullable
     * property has to become the text (or switch state) the input is bound to.
     * Absence maps to the form's initial value, so a missing number edits as
     * an empty field rather than as the text {@code "null"}.
     * </p>
     *
     * @param  source the expression yielding the row's property value.
     * @return        the Kotlin expression yielding the form's representation.
     */
    String formExpression(final String source) {

        return switch (this) {

            case BOOLEAN -> source + " ?: false";
            case ENUM -> source + "?.name.orEmpty()";
            case NUMBER -> source + "?.toString().orEmpty()";
            case PICKER -> source + "?.id.orEmpty()";
            case TEXT -> source + ".orEmpty()";
        };
    }

    /**
     * Returns the Kotlin type a field's parsed accessor yields.
     *
     * <p>
     * Nullable for everything the form can fail to parse: a number that is
     * still being typed and an enum name that matches nothing both yield
     * {@code null} rather than throwing mid-keystroke.
     * </p>
     *
     * @param  field the frontend field.
     * @return       the Kotlin type of the parsed value.
     */
    static String parsedTypeOf(final FrontendFieldModel field) {

        // A to-one field's declared type is the RELATED ENTITY, but the form submits its identifier:
        // rendering the declared type here would give the accessor a type the picker never produces
        // and the request never carries.
        if (of(field) == PICKER) {

            return PICKER_PARSED_TYPE;
        }

        return KotlinTypeNames.renderNullable(field.type());
    }

    /**
     * Renders the guard under which this field contributes an error, or an empty
     * string when it never can.
     *
     * <p>
     * A required check waits for {@code submitted}, so an untouched form does
     * not accuse the user of leaving fields blank before they have started. A
     * parse failure reports immediately, because there the user has typed
     * something that cannot work.
     * </p>
     *
     * @param  field the frontend field.
     * @return       the Kotlin {@code if (...)} guard, or empty.
     */
    String errorCondition(final FrontendFieldModel field) {

        if (this == BOOLEAN) {

            return "";
        }

        if (this == TEXT || this == PICKER) {

            return requiredGuard(field);
        }
        return "if (" + field.name() + ".isNotEmpty() && " + field.name() + "Value == null)";
    }

    /**
     * Renders the {@code KeyboardOptions} this kind is entered with.
     *
     * <p>
     * A numeric field given a full text keyboard makes the user find the digits
     * themselves and lets them type characters the field can never accept. The
     * keyboard is a property of what is being entered, so it is decided here,
     * beside the parsing, rather than left to each screen.
     * </p>
     *
     * @param  field the frontend field.
     * @return       the Kotlin expression, or an empty string when the platform
     *               default is right.
     */
    String keyboardOptions(final FrontendFieldModel field) {

        if (this != NUMBER) {

            return "";
        }
        return "KeyboardOptions(keyboardType = " + keyboardType(field) + ')';
    }

    // A decimal keyboard shows the separator an integer field would have to reject, so the two
    // numeric families get different keyboards rather than one that is wrong half the time.
    private static String keyboardType(final FrontendFieldModel field) {

        final String rendered = KotlinTypeNames.render(field.type());

        if (KOTLIN_DOUBLE.equals(rendered) || KOTLIN_FLOAT.equals(rendered)) {

            return "KeyboardType.Decimal";
        }
        return "KeyboardType.Number";
    }

    /**
     * Returns the {@code FieldError} constant this kind reports.
     *
     * @return the constant name.
     */
    String errorName() {

        return switch (this) {

            case NUMBER -> "NOT_A_NUMBER";
            case ENUM -> "NOT_A_CHOICE";
            default -> "REQUIRED";
        };
    }

    private static String requiredGuard(final FrontendFieldModel field) {

        if (field.required()) {

            return "if (submitted && " + field.name() + ".isBlank())";
        }
        return "";
    }

    private static String enumParse(final FrontendFieldModel field, final String source) {

        final String type = KotlinTypeNames.render(field.type());
        return "enumValues<" + type + ">().firstOrNull { it.name == " + source + " }";
    }

    private static String numericParse(final FrontendFieldModel field) {

        final TypeName boxed = field.type().box();
        return "to" + simpleName(boxed) + "OrNull()";
    }

    private static String simpleName(final TypeName boxed) {

        final String rendered = KotlinTypeNames.render(boxed);
        return rendered.substring(rendered.lastIndexOf('.') + 1);
    }
}
