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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generator-side helper that turns a target field's declared
 * {@link TypeName} into the {@link CodeBlock} that compares a
 * strongly-typed Java value against a loosely-typed JSON-tree
 * value at runtime per RFC 6902 §4.6 — the precondition pattern
 * used by the {@code test} verb.
 *
 * <p>
 * Mirrors {@link PatchValueCoercionDispatcher} but emits
 * {@code PatchTestEquality.*Equal(typed, wire[, EnumType.class])}
 * calls instead of {@code PatchValueCoercion.to*(wire)} calls.
 * The choice of comparator method ({@code stringEqual},
 * {@code numericEqual}, {@code uuidEqual}, {@code enumEqual},
 * etc.) depends on the field's declared type because numeric
 * equivalence is mathematical (RFC 6902 §4.6 — {@code 1.0}
 * equals {@code 1}) while string equivalence is by character
 * sequence and other shapes coerce-then-compare quietly
 * (failed coercions report the precondition as not satisfied
 * rather than throwing).
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PatchApplierGenerator
 * @see    JsonPatchWalkerEmitter
 * @since  0.9.0
 */
final class PatchTestEqualityDispatcher {

    /** Package name for {@code java.util.*} types referenced below. */
    private static final String JAVA_UTIL = "java.util";

    /** Package name for {@code java.time.*} types referenced below. */
    private static final String JAVA_TIME = "java.time";

    /** Package name for {@code java.math.*} types referenced below. */
    private static final String JAVA_MATH = "java.math";

    /** Package name for {@code java.lang.*} types referenced below. */
    private static final String JAVA_LANG = "java.lang";

    /** Method-call template used for the typed two-argument {@code PatchTestEquality.*Equal(typed, wire)} dispatch. */
    private static final String EQUAL_CALL_TEMPLATE = "$T.$N($L, $L)";

    /** Comparator method emitted for any {@link Number}-shaped leaf — RFC 6902 §4.6 mathematical equivalence. */
    private static final String NUMERIC_EQUAL = "numericEqual";

    /** Coercer method name shared by {@link java.time.OffsetDateTime} and {@link java.time.ZonedDateTime}. */
    private static final String TO_OFFSET_DATE_TIME = "toOffsetDateTime";

    /**
     * Lookup from the boxed {@link TypeName} of a target field to the
     * name of the {@code PatchTestEquality.*Equal} method that knows
     * how to compare a typed value against a JSON-tree value of the
     * same shape. Numeric leaves all share {@code numericEqual} so
     * that {@code 1.0} compares equal to {@code 1} (RFC 6902 §4.6
     * mathematical equivalence). Temporal leaves dispatch through
     * {@code coercedEqual} with a per-type quiet-coercer reference
     * picked by the caller.
     */
    private static final Map<ClassName, String> EQUAL_METHOD_BY_TYPE = buildEqualMethodLookup();

    /**
     * Lookup from the boxed {@link TypeName} of a temporal target
     * field to the name of the
     * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.PatchValueCoercion}
     * method-reference that
     * {@link dev.daymor.ultimanexus.jvm.application.contract.patch.PatchTestEquality#coercedEqual}
     * uses to coerce the wire value into a comparable form.
     */
    private static final Map<ClassName, String> TEMPORAL_COERCER_BY_TYPE = buildTemporalCoercerLookup();

    private PatchTestEqualityDispatcher() {

        // Not instantiable
    }

    /**
     * Returns the {@link CodeBlock} that produces a boolean
     * test-equality result at runtime by comparing the strongly-
     * typed {@code typedExpr} expression against the raw
     * {@code wireExpr} expression. Both arguments are arbitrary
     * Java expressions — the typical call sites pass either a
     * local-variable name (e.g. {@code "typed"}) or a property
     * accessor chain (e.g. {@code "target.getCity()"}).
     *
     * @param  fieldType the target field's JavaPoet type.
     * @param  isEnum    whether the target type is an enum.
     * @param  typedExpr the Java expression producing the
     *                   strongly-typed value.
     * @param  wireExpr  the Java expression producing the untyped
     *                   JSON-tree wire value.
     * @return           the comparison {@link CodeBlock}.
     */
    static CodeBlock equality(
        final TypeName fieldType, final boolean isEnum, final String typedExpr, final String wireExpr) {

        final TypeName boxed = fieldType.box();

        if (isEnum && boxed instanceof final ClassName enumClass) {

            return CodeBlock.of("$T.enumEqual($T.class, $L, $L)", SpringClassNames.PATCH_TEST_EQUALITY, enumClass,
                typedExpr, wireExpr);
        }

        if (boxed instanceof final ClassName className) {

            return resolveByClassName(className, typedExpr, wireExpr);
        }
        return defaultObjectEqual(typedExpr, wireExpr);
    }

    private static
        CodeBlock resolveByClassName(final ClassName className, final String typedExpr, final String wireExpr) {

        final String methodName = EQUAL_METHOD_BY_TYPE.get(className);

        if (methodName != null) {

            return CodeBlock.of(EQUAL_CALL_TEMPLATE, SpringClassNames.PATCH_TEST_EQUALITY, methodName, typedExpr,
                wireExpr);
        }
        final String coercer = TEMPORAL_COERCER_BY_TYPE.get(className);

        if (coercer != null) {

            return CodeBlock.of("$T.coercedEqual($L, $L, $T::$N)", SpringClassNames.PATCH_TEST_EQUALITY, typedExpr,
                wireExpr, SpringClassNames.PATCH_VALUE_COERCION, coercer);
        }
        return defaultObjectEqual(typedExpr, wireExpr);
    }

    private static CodeBlock defaultObjectEqual(final String typedExpr, final String wireExpr) {

        return CodeBlock.of("$T.equals($L, $L)", Objects.class, typedExpr, wireExpr);
    }

    private static Map<ClassName, String> buildEqualMethodLookup() {

        final Map<ClassName, String> lookup = new LinkedHashMap<>();
        lookup.put(ClassName.get(JAVA_UTIL, "UUID"), "uuidEqual");
        lookup.put(ClassName.get(JAVA_LANG, "String"), "stringEqual");
        lookup.put(ClassName.get(JAVA_LANG, "Boolean"), "booleanEqual");
        lookup.put(ClassName.get(JAVA_MATH, "BigDecimal"), NUMERIC_EQUAL);
        lookup.put(ClassName.get(JAVA_MATH, "BigInteger"), NUMERIC_EQUAL);
        lookup.put(ClassName.get(JAVA_LANG, "Long"), NUMERIC_EQUAL);
        lookup.put(ClassName.get(JAVA_LANG, "Integer"), NUMERIC_EQUAL);
        lookup.put(ClassName.get(JAVA_LANG, "Short"), NUMERIC_EQUAL);
        lookup.put(ClassName.get(JAVA_LANG, "Byte"), NUMERIC_EQUAL);
        lookup.put(ClassName.get(JAVA_LANG, "Double"), NUMERIC_EQUAL);
        lookup.put(ClassName.get(JAVA_LANG, "Float"), NUMERIC_EQUAL);
        return Collections.unmodifiableMap(lookup);
    }

    private static Map<ClassName, String> buildTemporalCoercerLookup() {

        final Map<ClassName, String> lookup = new LinkedHashMap<>();
        lookup.put(ClassName.get(JAVA_TIME, "Instant"), "toInstant");
        lookup.put(ClassName.get(JAVA_TIME, "LocalDate"), "toLocalDate");
        lookup.put(ClassName.get(JAVA_TIME, "LocalDateTime"), "toLocalDateTime");
        lookup.put(ClassName.get(JAVA_TIME, "OffsetDateTime"), TO_OFFSET_DATE_TIME);
        lookup.put(ClassName.get(JAVA_TIME, "ZonedDateTime"), TO_OFFSET_DATE_TIME);
        return Collections.unmodifiableMap(lookup);
    }
}
