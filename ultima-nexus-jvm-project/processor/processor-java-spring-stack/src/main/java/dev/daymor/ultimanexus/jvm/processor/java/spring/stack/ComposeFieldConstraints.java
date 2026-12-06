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

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * Renders the Kotlin checks that hold a form to the same bounds the server
 * enforces.
 *
 * <p>
 * A constraint declared on the entity and applied only on the server costs the
 * user a round trip to discover: the value is typed, submitted, refused, and
 * comes back as a message about a field the form already had the information to
 * flag. These checks close that gap for the bounds a form can evaluate locally —
 * a numeric range, a text length, a pattern — while leaving anything needing the
 * database (uniqueness, a cross-field rule) to the server, which is the only
 * place it can be decided.
 * </p>
 *
 * <p>
 * Each check guards on the value having parsed, so it cannot fire on top of a
 * parse failure and replace the more specific message with a less specific one.
 * </p>
 *
 * {@snippet :
 *
 * List<String> checks = ComposeFieldConstraints.checksFor(field, ComposeFieldKind.NUMBER);
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeFormStateGenerator
 * @since  0.9.0
 */
final class ComposeFieldConstraints {

    /** Kotlin's elvis, defaulting an unparsed value to the bound so neither check fires. */
    private static final String ELVIS = " ?: ";

    private ComposeFieldConstraints() {

        // Not instantiable
    }

    /**
     * Renders every locally evaluable check the field's constraints imply, as
     * {@code condition → FieldError} pairs.
     *
     * @param  field the frontend field.
     * @param  kind  how the field is entered.
     * @return       the checks, in the order they should be emitted.
     */
    static List<Check> checksFor(final FrontendFieldModel field, final ComposeFieldKind kind) {

        final FieldConstraints constraints = field.constraints();

        if (!constraints.declared()) {

            return List.of();
        }
        return switch (kind) {

            case NUMBER -> numericChecks(field, constraints);
            case TEXT -> textChecks(field, constraints);
            // A picker offers only records that exist, so a length or range declared on the field
            // describes the related entity rather than the identifier the form submits.
            case BOOLEAN, ENUM, PICKER -> List.of();
        };
    }

    private static List<Check> numericChecks(final FrontendFieldModel field, final FieldConstraints constraints) {

        final List<Check> checks = new ArrayList<>(2);
        final String value = field.name() + "Value";

        if (constraints.minimum() != null) {

            checks.add(new Check(lessThan(value, constraints.minimum()), "TOO_SMALL"));
        }

        if (constraints.maximum() != null) {

            checks.add(new Check(greaterThan(value, constraints.maximum()), "TOO_LARGE"));
        }
        return List.copyOf(checks);
    }

    // A safe call rather than a null guard plus a comparison: the parsed value is a property with a
    // custom getter, which Kotlin cannot smart-cast, so `x != null && x < n` does not compile. The
    // elvis default is chosen so an unparsed value fails neither bound -- the parse failure has already
    // been reported, and reporting a range error on top of it would replace the specific message with
    // a vaguer one.
    private static String lessThan(final String value, final Long bound) {

        return '(' + value + ELVIS + bound + ") < " + bound;
    }

    private static String greaterThan(final String value, final Long bound) {

        return '(' + value + ELVIS + bound + ") > " + bound;
    }

    private static List<Check> textChecks(final FrontendFieldModel field, final FieldConstraints constraints) {

        final List<Check> checks = new ArrayList<>(3);
        final String name = field.name();

        if (constraints.minimumLength() != null && constraints.minimumLength() > 0) {

            checks.add(
                new Check(name + ".isNotEmpty() && " + name + ".length < " + constraints.minimumLength(), "TOO_SHORT"));
        }

        if (constraints.maximumLength() != null) {

            checks.add(new Check(name + ".length > " + constraints.maximumLength(), "TOO_LONG"));
        }

        if (constraints.pattern() != null) {

            checks.add(new Check(
                name + ".isNotEmpty() && !Regex(\"" + escape(constraints.pattern()) + "\").matches(" + name + ')',
                "BAD_FORMAT"));
        }
        return List.copyOf(checks);
    }

    // The pattern travels from a Java annotation member into a Kotlin string literal, so the two
    // characters that would end or reinterpret that literal have to survive as themselves.
    private static String escape(final String pattern) {

        return pattern.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /**
     * One check: the Kotlin condition under which a field is unacceptable, and
     * the {@code FieldError} constant it reports.
     *
     * @param  condition the Kotlin boolean expression.
     * @param  error     the {@code FieldError} constant name.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    record Check(String condition, String error) {}
}
