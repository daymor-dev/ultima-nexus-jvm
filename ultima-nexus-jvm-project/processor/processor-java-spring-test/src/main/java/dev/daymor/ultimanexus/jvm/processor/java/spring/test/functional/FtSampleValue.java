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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationBounds;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SampleValues;

/**
 * Produces a JSON value literal for a generated-test request body
 * field, chosen so it satisfies the field's common bean-validation
 * constraints out of the box.
 *
 * <p>
 * String scalars get a short {@code "Sample <field>"} value; every
 * numeric type gets {@code 100} (or {@code 100.0} for floating-point),
 * a positive value deliberately larger than a sample string's length
 * so cross-field invariants of the common
 * "{@code numeric >= text.length()}" shape hold; booleans get
 * {@code true}; temporals their shared ISO-8601 sample; an enum its
 * first declared constant, read from the entity's property catalog.
 * Types the generator cannot sample safely (UUIDs other than the id,
 * nested objects) return {@code null} so the caller omits the field —
 * those columns are either nullable on the request shape or covered by
 * a hand-written test.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FtSampleValue {

    /** Sample value for every integral numeric body field. */
    private static final String SAMPLE_INTEGRAL = "100";

    /** Sample value for every floating-point numeric body field. */
    private static final String SAMPLE_DECIMAL = "100.0";

    /** Sample value for a boolean body field. */
    private static final String SAMPLE_BOOLEAN = "true";

    /** The identifier field's name. */
    private static final String ID_FIELD = "id";

    /** The {@code java.math} package. */
    private static final String JAVA_MATH = "java.math";

    /** Integral numeric types (boxed and primitive) sampled with {@link #SAMPLE_INTEGRAL}. */
    private static final Set<TypeName> INTEGRAL_TYPES = Set.of(TypeName.INT, TypeName.LONG, TypeName.SHORT,
        TypeName.BYTE, ClassName.get(Integer.class), ClassName.get(Long.class), ClassName.get(Short.class),
        ClassName.get(Byte.class), ClassName.get(JAVA_MATH, "BigInteger"));

    /** Floating-point numeric types (boxed and primitive) sampled with {@link #SAMPLE_DECIMAL}. */
    private static final Set<TypeName> DECIMAL_TYPES = Set.of(TypeName.DOUBLE, TypeName.FLOAT,
        ClassName.get(Double.class), ClassName.get(Float.class), ClassName.get(JAVA_MATH, "BigDecimal"));

    /** Boolean types (boxed and primitive). */
    private static final Set<TypeName> BOOLEAN_TYPES = Set.of(TypeName.BOOLEAN, ClassName.get(Boolean.class));

    private FtSampleValue() {

        // Not instantiable
    }

    /**
     * Returns the JSON value literal for the property — already quoted
     * for strings and enum constants, bare for numbers and booleans — or
     * {@code null} when the type cannot be sampled and the field should be
     * omitted.
     *
     * @param  property the property descriptor
     * @param  catalog  the entity's properties, with the constants of each
     *                  enum-typed one
     * @return          the JSON value literal, or {@code null} to omit
     */
    static @Nullable String jsonValue(final PropertyDescriptor property, final PropertyCatalog catalog) {

        if (!property.isEnum()) {

            return jsonValue(property);
        }
        // The first declared constant is the one the test-data builder seeds, so a row written through
        // the API and a row written through the repository agree on the value.
        final List<String> constants = catalog.enumConstantsOf(property.fieldName());

        if (constants.isEmpty()) {

            return null;
        }
        return '"' + constants.getFirst() + '"';
    }

    /**
     * Returns the JSON value literal for a non-enum property — already
     * quoted for strings, bare for numbers and booleans — or {@code null}
     * when the type cannot be sampled and the field should be omitted.
     *
     * @param  property the property descriptor
     * @return          the JSON value literal, or {@code null} to omit
     */
    static @Nullable String jsonValue(final PropertyDescriptor property) {

        final String sampled = jsonValue(property.type(), property.fieldName());
        final String uuid = SampleValues.forUuidType(property.type());

        // A UUID property that is not the key is data the row cannot be stored without when it is
        // required; the key itself is allocated by the store or spliced in by the caller.
        if (sampled == null && uuid != null && !ID_FIELD.equals(property.fieldName())) {

            return '"' + uuid + '"';
        }

        if (SAMPLE_INTEGRAL.equals(sampled)) {

            // A body value below the field's own @Min is rejected by the validating boundary before
            // the handler ever runs, so the generated write test fails on a constant this generator
            // chose rather than on anything the application did.
            return Long.toString(ValidationBounds.sampleWithin(property, Long.parseLong(SAMPLE_INTEGRAL)));
        }
        return sampled;
    }

    /**
     * Returns the JSON value literal for a type / field-name pair —
     * already quoted for strings, bare for numbers and booleans — or
     * {@code null} when the type cannot be sampled and the field should
     * be omitted. Used to synthesise a request body from a method
     * signature (for example a business-action command) where only the
     * parameter type and name are known.
     *
     * @param  type      the value type
     * @param  fieldName the field / parameter name (seeds the string
     *                   sample)
     * @return           the JSON value literal, or {@code null} to omit
     */
    static @Nullable String jsonValue(final TypeName type, final String fieldName) {

        final String result;

        if (ClassName.get(String.class).equals(type)) {

            result = '"' + SampleValues.forStringField(fieldName) + '"';
        } else if (INTEGRAL_TYPES.contains(type)) {

            result = SAMPLE_INTEGRAL;
        } else if (DECIMAL_TYPES.contains(type)) {

            result = SAMPLE_DECIMAL;
        } else if (BOOLEAN_TYPES.contains(type)) {

            result = SAMPLE_BOOLEAN;
        } else {

            result = quotedTemporal(type);
        }
        return result;
    }

    // A temporal travels as a JSON string, so it is quoted here rather than emitted bare the way the
    // numeric and boolean samples are.
    private static @Nullable String quotedTemporal(final TypeName type) {

        final String temporal = SampleValues.forTemporalType(type);

        if (temporal == null) {

            return null;
        }
        return '"' + temporal + '"';
    }
}
