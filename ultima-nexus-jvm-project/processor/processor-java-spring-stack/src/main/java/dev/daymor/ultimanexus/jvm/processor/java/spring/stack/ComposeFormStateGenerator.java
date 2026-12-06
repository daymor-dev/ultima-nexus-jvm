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

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * Emits an entity's editable form state — what the form currently holds, what
 * each value parses to, and which values are not yet acceptable.
 *
 * <p>
 * The form holds what was <em>typed</em>, not what it parses to, so a
 * half-entered number survives a recomposition instead of snapping back. Each
 * field therefore gets three members: the raw value the input is bound to, a
 * {@code Value} accessor yielding the parsed type the request DTO wants, and an
 * {@code Error} accessor naming why it is not acceptable yet.
 * </p>
 *
 * <p>
 * Errors are computed rather than stored, so they cannot fall out of step with
 * the value they describe. A {@code submitted} flag lets a screen stay quiet
 * until the user has actually tried — reporting "required" on an untouched
 * empty form is noise, not help.
 * </p>
 *
 * {@snippet :
 *
 * String formState = new ComposeFormStateGenerator(metadata, view).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeStateGenerator
 * @since  0.9.0
 */
final class ComposeFormStateGenerator {

    /** The class-level documentation and opening of the form-state record. */
    private static final String OPEN_TEMPLATE
        = """
          /**
           * The editable form backing the {entity} create-and-edit screen.
           *
           * Holds what was typed rather than what it parses to, so a partially entered
           * value survives a recomposition. Do not edit; regenerated on every build.
           */
          public data class {entity}FormState(
          """;

    /** The validity summary every form exposes. */
    private static final String CLOSE_TEMPLATE = """
                                                     val submitted: Boolean = false,
                                                 ) {

                                                 {valueAccessors}
                                                     public val errors: Map<String, FieldError> = buildMap {
                                                 {errorEntries}    }

                                                     public val isValid: Boolean = errors.isEmpty()
                                                 }
                                                 """;

    /** One raw-value property per editable field. */
    private static final String PROPERTY_TEMPLATE = "    val {field}: {type} = {initial},\n";

    /** One parsed accessor per editable field. */
    private static final String VALUE_TEMPLATE = "    public val {field}Value: {parsedType} get() = {parse}\n";

    /** One error entry per editable field that can be unacceptable. */
    private static final String ERROR_ENTRY_TEMPLATE = "        {condition} put(\"{field}\", FieldError.{error})\n";

    /** The field placeholder. */
    private static final String FIELD_KEY = "{field}";

    /** The placeholder for an error entry's guard. */
    private static final String CONDITION_KEY = "{condition}";

    /** The placeholder for an error entry's FieldError constant. */
    private static final String ERROR_KEY = "{error}";

    /** The entity the form is generated for. */
    private final EntityMetadata metadata;

    /** The entity's resolved frontend view surface. */
    private final FrontendViewModel view;

    /** Decides which field is the owner, which the form holds but never validates. */
    private final ComposeOwnership ownership;

    /**
     * Creates a generator for an entity's form state.
     *
     * @param metadata the entity the form is generated for.
     * @param view     the entity's resolved frontend view surface.
     */
    ComposeFormStateGenerator(final EntityMetadata metadata, final FrontendViewModel view) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.view = Objects.requireNonNull(view, "view");
        this.ownership = new ComposeOwnership(this.metadata, this.view);
    }

    /**
     * Renders the form-state record.
     *
     * @return the generated Kotlin source.
     */
    String generate() {

        final StringBuilder source = new StringBuilder(640);
        source.append(OPEN_TEMPLATE.replace("{entity}", metadata.entitySimpleName()));

        for (final FrontendFieldModel field: view.editableFields()) {

            final ComposeFieldKind kind = ComposeFieldKind.of(field);
            source.append(PROPERTY_TEMPLATE.replace("{type}", kind.formType())
                .replace("{initial}", kind.initialValue())
                .replace(FIELD_KEY, field.name()));
        }
        return source
            .append(
                CLOSE_TEMPLATE.replace("{valueAccessors}", valueAccessors()).replace("{errorEntries}", errorEntries()))
            .toString();
    }

    private String valueAccessors() {

        final StringBuilder accessors = new StringBuilder(320);

        for (final FrontendFieldModel field: view.editableFields()) {

            final ComposeFieldKind kind = ComposeFieldKind.of(field);
            accessors.append(VALUE_TEMPLATE.replace("{parsedType}", parsedType(field, kind))
                .replace("{parse}", ComposeConditionalFields.valueWhileShown(field, parse(field, kind)))
                .replace(FIELD_KEY, field.name()));
        }
        return accessors.toString();
    }

    // An owner left empty is sent as absent, never as "": the server reads absent as "the caller's own"
    // or "shared" depending on who asks, while an empty name would be stored as an owner nobody is.
    private String parse(final FrontendFieldModel field, final ComposeFieldKind kind) {

        if (ownership.isOwnerField(field) && kind == ComposeFieldKind.TEXT) {

            return field.name() + ".ifBlank { null }";
        }
        return kind.parseExpression(field, field.name());
    }

    private static String parsedType(final FrontendFieldModel field, final ComposeFieldKind kind) {

        if (kind == ComposeFieldKind.BOOLEAN) {

            return kind.formType();
        }
        return ComposeFieldKind.parsedTypeOf(field);
    }

    private String errorEntries() {

        final StringBuilder entries = new StringBuilder(320);

        for (final FrontendFieldModel field: view.editableFields()) {

            // The owner has no input to show an error beside, and the server fills it in, so a
            // declared constraint on it must not hold the form back.
            if (ownership.isOwnerField(field)) {

                continue;
            }
            final ComposeFieldKind kind = ComposeFieldKind.of(field);
            final String condition = kind.errorCondition(field);

            if (!condition.isEmpty()) {

                entries.append(
                    ERROR_ENTRY_TEMPLATE.replace(CONDITION_KEY, ComposeConditionalFields.whileShown(field, condition))
                        .replace(ERROR_KEY, kind.errorName())
                        .replace(FIELD_KEY, field.name()));
            }
            appendConstraintEntries(entries, field, kind);
        }
        return entries.toString();
    }

    // Emitted after the parse and required checks because the map is built with put: a constraint
    // check must not overwrite the more specific reason a value could not be read at all.
    private static void appendConstraintEntries(
        final StringBuilder entries, final FrontendFieldModel field, final ComposeFieldKind kind) {

        for (final ComposeFieldConstraints.Check check: ComposeFieldConstraints.checksFor(field, kind)) {

            entries.append(ERROR_ENTRY_TEMPLATE
                .replace(CONDITION_KEY, ComposeConditionalFields.whileShown(field, "if (" + check.condition() + ')'))
                .replace(ERROR_KEY, check.error())
                .replace(FIELD_KEY, field.name()));
        }
    }
}
