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
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import org.jspecify.annotations.Nullable;

/**
 * The bounds a property's Bean Validation annotations declare, as data a
 * frontend generator can render a check from.
 *
 * <p>
 * A constraint the server enforces and the form does not is a round trip the
 * user pays for: the value is typed, submitted, refused, and comes back as a
 * message about a field the form could have flagged before the request left.
 * Reading the declarations here — once, from the annotations already on the
 * property — is what lets every frontend apply the same rule the server will.
 * </p>
 *
 * {@snippet :
 *
 * FieldConstraints constraints = FieldConstraints.of(property);
 *
 * if (constraints.maximumLength() != null) {
 *
 *     // emit a length check the form applies before submitting
 * }
 * }
 *
 * @param  minimum       the smallest accepted number, or {@code null}.
 * @param  maximum       the largest accepted number, or {@code null}.
 * @param  minimumLength the shortest accepted text, or {@code null}.
 * @param  maximumLength the longest accepted text, or {@code null}.
 * @param  pattern       the regular expression the text must match, or {@code null}.
 * @author               Malcolm Rozé
 * @see                  ValidationBounds
 * @since                0.9.0
 */
public record FieldConstraints(
    @Nullable Long minimum, @Nullable Long maximum, @Nullable Integer minimumLength, @Nullable Integer maximumLength,
    @Nullable String pattern) {

    /** The Bean Validation constraints package. */
    private static final String CONSTRAINTS = "jakarta.validation.constraints";

    /** A property declaring nothing. */
    private static final FieldConstraints NONE = new FieldConstraints(null, null, null, null, null);

    /**
     * Reads every bound the property declares.
     *
     * @param  property the property whose constraints are read.
     * @return          the declared bounds, all absent when none is declared.
     */
    public static FieldConstraints of(final PropertyDescriptor property) {

        final @Nullable Long minimum = ValidationBounds.minimumOf(property);
        final @Nullable Long maximum = ValidationBounds.maximumOf(property);
        final @Nullable AnnotationSpec size = annotation(property, "Size");
        final @Nullable AnnotationSpec pattern = annotation(property, "Pattern");

        if (minimum == null && maximum == null && size == null && pattern == null) {

            return NONE;
        }
        return new FieldConstraints(minimum, maximum, intMember(size, "min"), intMember(size, "max"),
            stringMember(pattern, "regexp"));
    }

    /**
     * The constraints of a property declaring none.
     *
     * @return the empty bounds.
     */
    public static FieldConstraints none() {

        return NONE;
    }

    /**
     * Whether any bound at all is declared.
     *
     * @return {@code true} when at least one constraint was read.
     */
    public boolean declared() {

        return minimum != null || maximum != null || minimumLength != null || maximumLength != null || pattern != null;
    }

    private static @Nullable AnnotationSpec annotation(final PropertyDescriptor property, final String simpleName) {

        final ClassName wanted = ClassName.get(CONSTRAINTS, simpleName);

        for (final AnnotationSpec annotation: property.annotations()) {

            if (wanted.equals(annotation.type)) {

                return annotation;
            }
        }
        return null;
    }

    private static @Nullable Integer intMember(final @Nullable AnnotationSpec annotation, final String member) {

        final @Nullable String raw = rawMember(annotation, member);

        if (raw == null) {

            return null;
        }

        try {

            return Integer.valueOf(raw.replace("L", "").trim());
        } catch (final NumberFormatException ignored) {

            return null;
        }
    }

    private static @Nullable String stringMember(final @Nullable AnnotationSpec annotation, final String member) {

        final @Nullable String raw = rawMember(annotation, member);

        if (raw == null || raw.length() < 2 || raw.charAt(0) != '"') {

            return null;
        }
        return raw.substring(1, raw.length() - 1);
    }

    private static @Nullable String rawMember(final @Nullable AnnotationSpec annotation, final String member) {

        if (annotation == null) {

            return null;
        }

        for (final Map.Entry<String, List<CodeBlock>> entry: annotation.members.entrySet()) {

            if (member.equals(entry.getKey()) && !entry.getValue().isEmpty()) {

                return entry.getValue().get(0).toString();
            }
        }
        return null;
    }
}
