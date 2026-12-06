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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SampleValues;

/**
 * Produces a JSON value literal for a business-action command field in a
 * controller-slice integration test, and reports whether a parameter type
 * can be sampled.
 *
 * <p>
 * Strings get a {@code "Sample <field>"} value, integral numerics
 * {@code 100}, floating-point {@code 100.0}, booleans {@code true}, and a
 * {@link java.util.UUID} a fixed canonical literal. A type the helper
 * cannot sample (an enum, temporal, or nested object) makes the action
 * non-slice-testable so it is skipped — covered by the functional tier.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ActionSampleLiteral {

    /** Canonical UUID literal used for a sampled id-typed command field. */
    private static final String SAMPLE_UUID = "00000000-0000-0000-0000-000000000000";

    /** Sample for a floating-point value. */
    private static final String DECIMAL_SAMPLE = "100.0";

    /** Sample for a boolean value. */
    private static final String TRUE = "true";

    /** Codegen template parsing the canonical UUID sample. */
    private static final String UUID_PARSE = "$T.fromString($S)";

    /** Sample for an identifier of type {@code String}. */
    private static final String SAMPLE_STRING_ID = "sample-id";

    /** Integral numeric types (boxed and primitive). */
    private static final Set<TypeName> INTEGRAL_TYPES
        = Set.of(TypeName.INT, TypeName.LONG, TypeName.SHORT, TypeName.BYTE, ClassName.get(Integer.class),
            ClassName.get(Long.class), ClassName.get(Short.class), ClassName.get(Byte.class));

    /** Floating-point numeric types (boxed and primitive). */
    private static final Set<TypeName> DECIMAL_TYPES
        = Set.of(TypeName.DOUBLE, TypeName.FLOAT, ClassName.get(Double.class), ClassName.get(Float.class));

    /** Boolean types (boxed and primitive). */
    private static final Set<TypeName> BOOLEAN_TYPES = Set.of(TypeName.BOOLEAN, ClassName.get(Boolean.class));

    private ActionSampleLiteral() {

        // Not instantiable
    }

    /**
     * Returns whether the type can be sampled into a JSON literal.
     *
     * @param  type the value type
     * @return      {@code true} when the type is sampleable
     */
    public static boolean isSampleable(final TypeName type) {

        return jsonValue(type, "field") != null;
    }

    /**
     * Returns the JSON value literal for the type — already quoted for
     * strings, bare for numbers and booleans — or {@code null} when the
     * type cannot be sampled.
     *
     * @param  type the value type
     * @param  name the field / parameter name (seeds the string sample)
     * @return      the JSON value literal, or {@code null} to skip
     */
    public static @Nullable String jsonValue(final TypeName type, final String name) {

        final String result;

        if (ClassName.get(String.class).equals(type)) {

            result = '"' + SampleValues.forStringField(name) + '"';
        } else if (ClassName.get(UUID.class).equals(type)) {

            result = '"' + SAMPLE_UUID + '"';
        } else if (INTEGRAL_TYPES.contains(type)) {

            result = "100";
        } else if (DECIMAL_TYPES.contains(type)) {

            result = DECIMAL_SAMPLE;
        } else if (BOOLEAN_TYPES.contains(type)) {

            result = TRUE;
        } else {

            result = null;
        }
        return result;
    }

    /**
     * Returns the Java expression that builds the very value {@link #jsonValue} puts on the wire, so a test can
     * compare the command a controller bound against the one it expects.
     *
     * @param  type the value type
     * @param  name the field / parameter name (seeds the string sample)
     * @return      the Java expression, or {@code null} when the type cannot be sampled
     */
    public static @Nullable CodeBlock javaValue(final TypeName type, final String name) {

        final CodeBlock result;

        if (ClassName.get(String.class).equals(type)) {

            result = CodeBlock.of("$S", SampleValues.forStringField(name));
        } else if (ClassName.get(UUID.class).equals(type)) {

            result = CodeBlock.of(UUID_PARSE, UUID.class, SAMPLE_UUID);
        } else if (INTEGRAL_TYPES.contains(type)) {

            result = integral(type);
        } else if (DECIMAL_TYPES.contains(type)) {

            result = decimal(type);
        } else if (BOOLEAN_TYPES.contains(type)) {

            result = CodeBlock.of(TRUE);
        } else {

            result = null;
        }
        return result;
    }

    /**
     * Returns the path segment sampling an identifier of the given type, or {@code null} when the type is not one a
     * test can name in a URL.
     *
     * @param  idType the identifier type
     * @return        the path text, or {@code null}
     */
    public static @Nullable String idPath(final TypeName idType) {

        final String result;

        if (ClassName.get(UUID.class).equals(idType)) {

            result = SAMPLE_UUID;
        } else if (ClassName.get(Long.class).equals(idType) || ClassName.get(Integer.class).equals(idType)) {

            result = "1";
        } else if (ClassName.get(String.class).equals(idType)) {

            result = SAMPLE_STRING_ID;
        } else {

            result = null;
        }
        return result;
    }

    /**
     * Returns the Java expression that builds the identifier {@link #idPath} puts in the URL.
     *
     * @param  idType the identifier type
     * @return        the Java expression, or {@code null} when the type is not sampleable
     */
    public static @Nullable CodeBlock idValue(final TypeName idType) {

        final CodeBlock result;

        if (ClassName.get(UUID.class).equals(idType)) {

            result = CodeBlock.of(UUID_PARSE, UUID.class, SAMPLE_UUID);
        } else if (ClassName.get(Long.class).equals(idType)) {

            result = CodeBlock.of("1L");
        } else if (ClassName.get(Integer.class).equals(idType)) {

            result = CodeBlock.of("1");
        } else if (ClassName.get(String.class).equals(idType)) {

            result = CodeBlock.of("$S", SAMPLE_STRING_ID);
        } else {

            result = null;
        }
        return result;
    }

    private static TypeName primitive(final TypeName type) {

        if (type.isBoxedPrimitive()) {

            return type.unbox();
        }
        return type;
    }

    private static CodeBlock integral(final TypeName type) {

        final TypeName primitive = primitive(type);

        if (TypeName.LONG.equals(primitive)) {

            return CodeBlock.of("100L");
        }

        if (TypeName.SHORT.equals(primitive) || TypeName.BYTE.equals(primitive)) {

            return CodeBlock.of("($T) 100", primitive);
        }
        return CodeBlock.of("100");
    }

    private static CodeBlock decimal(final TypeName type) {

        final TypeName primitive = primitive(type);

        if (TypeName.FLOAT.equals(primitive)) {

            return CodeBlock.of("100.0f");
        }
        return CodeBlock.of(DECIMAL_SAMPLE);
    }
}
