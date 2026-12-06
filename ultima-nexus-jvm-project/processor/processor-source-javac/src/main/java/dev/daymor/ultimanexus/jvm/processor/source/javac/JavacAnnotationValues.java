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

package dev.daymor.ultimanexus.jvm.processor.source.javac;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.ExecutableElement;

/**
 * Extracts attribute values from a Java annotation mirror.
 *
 * <p>
 * The Java model wraps an attribute value in layers — an
 * {@link AnnotationValue} around a list of further {@link AnnotationValue}s for
 * an array attribute — so reading a plain constant means unwrapping until the
 * constant is reached. Keeping that here leaves the annotation view itself a
 * thin translation of the neutral contract.
 * </p>
 *
 * {@snippet :
 *
 * Optional<Object> raw = JavacAnnotationValues.scalar(mirror, "value");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JavacAnnotationValues {

    private JavacAnnotationValues() {

        // Not instantiable
    }

    /**
     * Reads an attribute's value, unwrapped to the underlying constant.
     *
     * <p>
     * An array attribute collapses to its first element, which is what makes a
     * scalar read of a single-valued array behave as the contract specifies.
     * </p>
     *
     * @param  mirror    the annotation to read
     * @param  attribute the attribute name
     * @return           the constant, or empty when the attribute is absent
     */
    static Optional<Object> scalar(final AnnotationMirror mirror, final String attribute) {

        return valueOf(mirror, attribute).map(JavacAnnotationValues::unwrap);
    }

    /**
     * Reads an attribute's raw annotation value, without unwrapping.
     *
     * @param  mirror    the annotation to read
     * @param  attribute the attribute name
     * @return           the value, or empty when the attribute is absent
     */
    static Optional<AnnotationValue> valueOf(final AnnotationMirror mirror, final String attribute) {

        for (final Map.Entry<? extends ExecutableElement, ? extends AnnotationValue> entry: mirror.getElementValues()
            .entrySet()) {

            if (attribute.equals(entry.getKey().getSimpleName().toString())) {

                return Optional.of(entry.getValue());
            }
        }
        return Optional.empty();
    }

    /**
     * Reads an array attribute's elements, preserving every element.
     *
     * @param  mirror    the annotation to read
     * @param  attribute the attribute name
     * @return           the elements, empty when the attribute is absent
     */
    static List<AnnotationValue> array(final AnnotationMirror mirror, final String attribute) {

        final Optional<AnnotationValue> raw = valueOf(mirror, attribute);

        if (raw.isEmpty() || !(raw.get().getValue() instanceof final List<?> values)) {

            return List.of();
        }
        final List<AnnotationValue> resolved = new ArrayList<>();

        for (final Object value: values) {

            if (value instanceof final AnnotationValue annotationValue) {

                resolved.add(annotationValue);
            }
        }
        return List.copyOf(resolved);
    }

    /**
     * Strips the annotation-value and single-element-list wrappers from a value.
     *
     * <p>
     * Each step must reach a strictly different object. A nested annotation is
     * its own value — javac's compound attribute returns {@code this} from
     * {@code getValue()} — so unwrapping it further would never terminate;
     * reaching a fixed point ends the walk and yields the annotation itself,
     * which is what a caller reading a nested-annotation attribute wants.
     * </p>
     *
     * @param  value the value to unwrap
     * @return       the underlying constant
     */
    // Identity comparison is intentional: the loop terminates on a fixed point —
    // a value whose unwrap step yields the very same object. An equals() check
    // would instead stop on any two distinct-but-equal values and truncate a
    // legitimate unwrap.
    @SuppressWarnings("PMD.CompareObjectsWithEquals")
    static Object unwrap(final Object value) {

        Object current = value;

        while (true) {

            final Object next;

            if (current instanceof final AnnotationValue nested) {

                next = nested.getValue();
            } else if (current instanceof final List<?> values && !values.isEmpty()) {

                next = values.get(0);
            } else {

                return current;
            }

            if (next == current) {

                return current;
            }
            current = next;
        }
    }

    /**
     * Returns the last segment of a qualified name.
     *
     * @param  qualified the qualified name
     * @return           the simple name
     */
    static String simpleName(final String qualified) {

        final int lastDot = qualified.lastIndexOf('.');

        if (lastDot < 0) {

            return qualified;
        }
        return qualified.substring(lastDot + 1);
    }
}
