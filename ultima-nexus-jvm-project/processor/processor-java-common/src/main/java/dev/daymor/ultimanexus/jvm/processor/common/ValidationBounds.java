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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

/**
 * Reads the numeric bounds a property's Bean Validation annotations
 * declare.
 *
 * <p>
 * A generator that synthesises a sample value — a test-data builder, a
 * request body, a benchmark fixture — must produce one the entity's own
 * constraints accept. A constant below a declared {@code @Min} makes
 * every generated write fail validation on persist, and the failure
 * points at the generated test rather than at the constant that caused
 * it.
 * </p>
 *
 * {@snippet :
 *
 * Long minimum = ValidationBounds.minimumOf(property);
 *
 * long sample = minimum == null ? 100L : Math.max(100L, minimum);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ValidationBounds {

    /** The Bean Validation constraints package. */
    private static final String CONSTRAINTS_PACKAGE = "jakarta.validation.constraints";

    /** Bean Validation's {@code @Min}. */
    private static final ClassName MIN = ClassName.get(CONSTRAINTS_PACKAGE, "Min");

    /** Bean Validation's {@code @Max}. */
    private static final ClassName MAX = ClassName.get(CONSTRAINTS_PACKAGE, "Max");

    private ValidationBounds() {

        // Not instantiable
    }

    /**
     * Returns the lower bound the property's {@code @Min} declares, or
     * {@code null} when it declares none.
     *
     * @param  property the property whose bound is read.
     * @return          the minimum, or {@code null}.
     */
    public static @Nullable Long minimumOf(final PropertyDescriptor property) {

        return boundOf(property, MIN);
    }

    /**
     * Returns the upper bound the property's {@code @Max} declares, or
     * {@code null} when it declares none.
     *
     * @param  property the property whose bound is read.
     * @return          the maximum, or {@code null}.
     */
    public static @Nullable Long maximumOf(final PropertyDescriptor property) {

        return boundOf(property, MAX);
    }

    /**
     * Returns a sample satisfying the property's declared bounds,
     * preferring the given default when it already fits.
     *
     * @param  property  the property being sampled.
     * @param  preferred the sample to use when it satisfies the bounds.
     * @return           a value within the declared bounds.
     */
    public static long sampleWithin(final PropertyDescriptor property, final long preferred) {

        final @Nullable Long minimum = minimumOf(property);
        final @Nullable Long maximum = maximumOf(property);
        long sample = preferred;

        if (minimum != null && sample < minimum) {

            sample = minimum;
        }

        if (maximum != null && sample > maximum) {

            sample = maximum;
        }
        return sample;
    }

    private static @Nullable Long boundOf(final PropertyDescriptor property, final ClassName annotationType) {

        for (final AnnotationSpec annotation: property.annotations()) {

            if (annotationType.equals(annotation.type)) {

                return firstLongMember(annotation);
            }
        }
        return null;
    }

    private static @Nullable Long firstLongMember(final AnnotationSpec annotation) {

        for (final List<CodeBlock> values: annotation.members.values()) {

            for (final CodeBlock value: values) {

                try {

                    return Long.valueOf(value.toString().replace("L", "").trim());
                } catch (final NumberFormatException ignored) {

                    return null;
                }
            }
        }
        return null;
    }
}
