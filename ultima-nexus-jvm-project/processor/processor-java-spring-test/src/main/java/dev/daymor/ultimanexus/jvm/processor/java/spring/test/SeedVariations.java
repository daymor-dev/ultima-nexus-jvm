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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Derives the per-row variation of one property from its type and its declared
 * Bean Validation bounds.
 *
 * <p>
 * The value of every row has to pass the same validation the application
 * applies to a create, or a seed posted over HTTP is refused where a seed
 * stored directly is not: a text value keeps within its {@code @Size} and its
 * {@code @Pattern}, a number within its {@code @Min} and {@code @Max}, for
 * every row up to {@link UniqueSeedFields#CAPACITY}.
 * </p>
 *
 * {@snippet :
 *
 * SeedVariation variation = SeedVariations.of(property); // null: no distinct value exists
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SeedVariations {

    /** The value row zero of a numeric or identifier variation takes, unless the bounds forbid it. */
    private static final long NUMBER_BASE = 1000;

    /** What separates the sample from the row index in a text value. */
    private static final String SEPARATOR = "-";

    /** The character a too-short text prefix is padded with. */
    private static final String PADDING = "0";

    /** Every character a letters-and-digits prefix drops. */
    private static final String NOT_ALPHANUMERIC = "[^A-Za-z0-9]";

    /** A backslash escape in Java source text, capturing the escaped character. */
    private static final Pattern SOURCE_ESCAPE = Pattern.compile("\\\\(.)");

    /** The text type. */
    private static final TypeName STRING = ClassName.get(String.class);

    /** The {@code java.util.UUID} type. */
    private static final TypeName UUID_TYPE = ClassName.get(UUID.class);

    /** The numeric types a row index can be added to, besides the primitives and their boxes. */
    private static final Set<TypeName> BIG_NUMBERS
        = Set.of(ClassName.get(BigDecimal.class), ClassName.get(BigInteger.class));

    /** The primitive numeric types a row index can be added to. */
    private static final Set<TypeName> PRIMITIVE_NUMBERS
        = Set.of(TypeName.INT, TypeName.LONG, TypeName.SHORT, TypeName.DOUBLE, TypeName.FLOAT);

    private SeedVariations() {

        // Not instantiable
    }

    /**
     * The variation of a property, when its type and bounds allow one.
     *
     * @param  property a scalar property.
     * @return          the variation, or {@code null} when the property's type
     *                  cannot carry a row index or its bounds leave no room for
     *                  enough distinct values.
     */
    static @Nullable SeedVariation of(final PropertyDescriptor property) {

        final TypeName type = property.type().withoutAnnotations();
        final FieldConstraints constraints = FieldConstraints.of(property);
        final @Nullable SeedVariation variation;

        if (STRING.equals(type)) {

            variation = textOf(property.fieldName(), constraints);
        } else if (isNumber(type)) {

            variation = numberOf(property.fieldName(), type, constraints);
        } else if (UUID_TYPE.equals(type)) {

            variation = new SeedVariation.Identifier(property.fieldName(), NUMBER_BASE);
        } else {

            variation = temporalOf(property.fieldName(), type);
        }
        return variation;
    }

    private static boolean isNumber(final TypeName type) {

        if (type.isBoxedPrimitive()) {

            return PRIMITIVE_NUMBERS.contains(type.unbox());
        }
        return PRIMITIVE_NUMBERS.contains(type) || BIG_NUMBERS.contains(type);
    }

    private static @Nullable SeedVariation temporalOf(final String fieldName, final TypeName type) {

        final String sample = SampleValues.forTemporalType(type);

        if (sample == null || !(type instanceof final ClassName temporal)) {

            return null;
        }
        return new SeedVariation.Temporal(fieldName, temporal, sample);
    }

    // Row zero takes the preferred base when it fits; a declared maximum pulls the base down so that every row up to
    // the capacity still fits, and a declared minimum then decides whether the range is wide enough at all.
    private static @Nullable
        SeedVariation numberOf(final String fieldName, final TypeName type, final FieldConstraints constraints) {

        final @Nullable Long minimum = constraints.minimum();
        final @Nullable Long maximum = constraints.maximum();
        long base = NUMBER_BASE;

        if (minimum != null && base < minimum) {

            base = minimum;
        }

        if (maximum != null && base + UniqueSeedFields.CAPACITY - 1 > maximum) {

            base = maximum - UniqueSeedFields.CAPACITY + 1;
        }

        if (minimum != null && base < minimum) {

            return null;
        }
        return new SeedVariation.Number(fieldName, type, base);
    }

    // The readable form comes first: the field's own sample, then the index. A declared length shortens or pads the
    // prefix, and a declared pattern is tried against every row the capacity covers, falling back to a prefix of
    // letters and digits only, then to the bare index. The first form every row satisfies is the one used.
    private static @Nullable SeedVariation textOf(final String fieldName, final FieldConstraints constraints) {

        final String sample = SampleValues.forStringField(fieldName);
        final List<String> candidates = List.of(sample + SEPARATOR, sample.replaceAll(NOT_ALPHANUMERIC, ""), "");
        final @Nullable String declaredPattern = constraints.pattern();
        final @Nullable Pattern pattern = compiled(declaredPattern);

        if (declaredPattern != null && pattern == null) {

            return null;
        }

        for (final String candidate: candidates) {

            final @Nullable String prefix = fitted(candidate, constraints);

            if (prefix != null && matchesEveryRow(prefix, pattern)) {

                return new SeedVariation.Text(fieldName, prefix);
            }
        }
        return null;
    }

    private static @Nullable String fitted(final String candidate, final FieldConstraints constraints) {

        final int digits = String.valueOf(UniqueSeedFields.CAPACITY - 1).length();
        final @Nullable Integer maximum = constraints.maximumLength();
        final @Nullable Integer minimum = constraints.minimumLength();
        String prefix = candidate;

        if (maximum != null && prefix.length() + digits > maximum) {

            prefix = prefix.substring(0, Math.max(0, maximum - digits));
        }

        if (minimum != null && prefix.length() + 1 < minimum) {

            prefix = prefix + PADDING.repeat(minimum - 1 - prefix.length());
        }

        if (maximum != null && prefix.length() + digits > maximum) {

            return null;
        }
        return prefix;
    }

    private static boolean matchesEveryRow(final String prefix, final @Nullable Pattern pattern) {

        if (pattern == null) {

            return true;
        }

        for (int row = 0; row < UniqueSeedFields.CAPACITY; row++) {

            if (!pattern.matcher(prefix + row).matches()) {

                return false;
            }
        }
        return true;
    }

    // The pattern is read back from the annotation as Java source text, so its escapes are undone before compiling;
    // a pattern Java cannot compile is one no value is known to satisfy.
    private static @Nullable Pattern compiled(final @Nullable String source) {

        if (source == null) {

            return null;
        }

        try {

            return Pattern.compile(SOURCE_ESCAPE.matcher(source)
                .replaceAll(escape -> Matcher.quoteReplacement(unescaped(escape.group(1)))));
        } catch (final PatternSyntaxException invalid) {

            return null;
        }
    }

    private static String unescaped(final String code) {

        return switch (code) {

            case "n" -> "\n";
            case "t" -> "\t";
            case "r" -> "\r";
            default -> code;
        };
    }
}
