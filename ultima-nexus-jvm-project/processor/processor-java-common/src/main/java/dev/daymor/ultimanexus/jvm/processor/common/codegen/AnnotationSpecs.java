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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

/**
 * Utilities for matching and querying {@link AnnotationSpec}
 * instances by their type name.
 *
 * <p>
 * These methods centralise the annotation-matching logic that
 * would otherwise be duplicated across property descriptors and
 * code generators.
 * </p>
 *
 * {@snippet :
 *
 * boolean nullable = AnnotationSpecs.hasSimpleName(spec, ProcessorClassNames.NULLABLE);
 *
 * boolean found = AnnotationSpecs.containsAnnotation(annotations, ProcessorClassNames.NULLABLE);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AnnotationSpecs {

    /** The root package of the Bean Validation API. */
    private static final String BEAN_VALIDATION_PACKAGE = "jakarta.validation";

    /** The name of an annotation's single-element member. */
    private static final String VALUE_MEMBER = "value";

    /** The delimiter of a string literal as JavaPoet renders it. */
    private static final char QUOTE = '"';

    private AnnotationSpecs() {}

    /**
     * Checks whether the given annotation spec has the same simple
     * name as the expected {@link ClassName}.
     *
     * {@snippet :
     *
     * boolean match = AnnotationSpecs.hasSimpleName(spec, ProcessorClassNames.NULLABLE);
     * }
     *
     * @param  spec     the annotation spec to inspect
     * @param  expected the expected class name
     * @return          {@code true} if the simple names match
     */
    public static boolean hasSimpleName(final AnnotationSpec spec, final ClassName expected) {

        return spec.type instanceof final ClassName className && expected.simpleName().equals(className.simpleName());
    }

    /**
     * Checks whether the annotation list contains an annotation
     * matching the expected {@link ClassName} by simple name.
     *
     * {@snippet :
     *
     * boolean nullable = AnnotationSpecs.containsAnnotation(annotations, ProcessorClassNames.NULLABLE);
     * }
     *
     * @param  annotations the list of annotations to search
     * @param  expected    the expected class name
     * @return             {@code true} if a match is found
     */
    public static boolean containsAnnotation(final List<AnnotationSpec> annotations, final ClassName expected) {

        return annotations.stream().anyMatch(spec -> hasSimpleName(spec, expected));
    }

    /**
     * Returns the {@code value} member of an annotation as plain text, with the
     * quotes of a string literal removed.
     *
     * {@snippet :
     *
     * String table = AnnotationSpecs.stringValue(inSecondaryTable); // "legacy_employee_details"
     * }
     *
     * @param  spec the annotation spec to read
     * @return      the unquoted {@code value} member, or an empty string when
     *              the annotation has none
     */
    public static String stringValue(final AnnotationSpec spec) {

        final List<CodeBlock> values = spec.members.get(VALUE_MEMBER);

        if (values == null || values.isEmpty()) {

            return "";
        }
        final String raw = values.getFirst().toString().trim();

        if (raw.length() >= 2 && raw.charAt(0) == QUOTE && raw.charAt(raw.length() - 1) == QUOTE) {

            return raw.substring(1, raw.length() - 1);
        }
        return raw;
    }

    /**
     * Returns the Bean Validation annotations among a property's
     * annotations — the constraints and {@code @Valid} — in declaration
     * order.
     *
     * <p>
     * A generated entity that also serves as the request body is validated
     * through these, so every store's entity generator must carry them onto
     * its fields, whatever mapping annotations it adds around them.
     * </p>
     *
     * {@snippet :
     *
     * field.addAnnotations(AnnotationSpecs.beanValidation(property.annotations()));
     * }
     *
     * @param  annotations the property's annotations
     * @return             the Bean Validation annotations among them
     */
    public static List<AnnotationSpec> beanValidation(final List<AnnotationSpec> annotations) {

        return annotations.stream()
            .filter(spec -> spec.type instanceof final ClassName className
                && className.packageName().startsWith(BEAN_VALIDATION_PACKAGE))
            .toList();
    }
}
