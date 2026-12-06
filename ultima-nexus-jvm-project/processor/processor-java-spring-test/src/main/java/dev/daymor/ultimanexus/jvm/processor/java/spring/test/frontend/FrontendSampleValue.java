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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;

/**
 * Produces a string-form sample value for a frontend field, matching the
 * write-path coercion the generated views apply.
 *
 * <p>
 * The generated htmx controller declares every editable field as a
 * {@code String} request parameter and coerces it to the field's declared type,
 * so the generated test submits a string that coerces cleanly: a number for a
 * numeric field, {@code "true"} for a boolean, a fixed UUID for a
 * {@code UUID} field, and a readable label for a text field. The values are
 * deterministic so the rendered-row assertion can look for them.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendSampleValue {

    /** A fixed sample UUID for {@code UUID} fields. */
    private static final String SAMPLE_UUID = "123e4567-e89b-12d3-a456-426614174000";

    /** A sample whole number for integral fields. */
    private static final String SAMPLE_LONG = "42";

    /** A sample decimal for {@code BigDecimal} / {@code Double} fields. */
    private static final String SAMPLE_DECIMAL = "19.95";

    /** A sample boolean. */
    private static final String SAMPLE_BOOLEAN = "true";

    /** String-form sample per boxed scalar simple name; text falls through to a label. */
    private static final Map<String, String> SAMPLES = Map.ofEntries(Map.entry("Long", SAMPLE_LONG),
        Map.entry("Integer", SAMPLE_LONG), Map.entry("Short", SAMPLE_LONG), Map.entry("Byte", SAMPLE_LONG),
        Map.entry("BigInteger", SAMPLE_LONG), Map.entry("Double", SAMPLE_DECIMAL), Map.entry("Float", SAMPLE_DECIMAL),
        Map.entry("BigDecimal", SAMPLE_DECIMAL), Map.entry("Boolean", SAMPLE_BOOLEAN), Map.entry("UUID", SAMPLE_UUID));

    private FrontendSampleValue() {

        // Not instantiable
    }

    /**
     * Returns the form value a generated test submits for a field, as a Java expression.
     *
     * <p>
     * An enum is submitted by the name of its first constant, read from the enum itself when the test runs, since
     * the form parses the value with {@code valueOf} and any other text is refused.
     * </p>
     *
     * @param  field the form field.
     * @return       the expression.
     */
    static CodeBlock expression(final FrontendFieldModel field) {

        if (field.isEnum() && field.type() instanceof final ClassName enumType) {

            return CodeBlock.of("$T.values()[0].name()", enumType);
        }
        return CodeBlock.of("$S", of(field.type(), field.name()));
    }

    /**
     * Returns a string-form sample value for a field of the given type and name.
     *
     * @param  type      the field's declared type
     * @param  fieldName the field name, used to make text samples readable
     * @return           a string that the generated view coerces to the type
     */
    static String of(final TypeName type, final String fieldName) {

        final String simple = simpleName(type.box());
        return SAMPLES.getOrDefault(simple, "Sample " + fieldName);
    }

    private static String simpleName(final TypeName type) {

        final String rendered = type.toString();
        final int lastDot = rendered.lastIndexOf('.');

        if (lastDot < 0) {

            return rendered;
        }
        return rendered.substring(lastDot + 1);
    }
}
