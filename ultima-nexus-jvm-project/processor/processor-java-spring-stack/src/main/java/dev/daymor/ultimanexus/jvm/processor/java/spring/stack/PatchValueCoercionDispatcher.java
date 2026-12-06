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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Generator-side helper that turns a target field's declared
 * {@link TypeName} into the {@link CodeBlock} that coerces a raw
 * JSON-tree value (typed as {@code Object}) into the matching
 * strongly-typed Java value at runtime.
 *
 * <p>
 * The choice between a direct cast, a {@code PatchValueCoercion.toX(...)}
 * call, or a {@code PatchValueCoercion.toEnum(EnumType.class, ...)}
 * call depends on which combinations of JSON tokens and Java types
 * the application's deserializer (Jackson, DSL-JSON, etc.) is likely
 * to produce. See {@code PatchValueCoercion} for the runtime
 * contract; this class is strictly the compile-time dispatcher
 * shared by the {@code MergePatch} and {@code JsonPatch} walker
 * emitters.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PatchApplierGenerator
 * @see    JsonPatchWalkerEmitter
 * @since  0.9.0
 */
final class PatchValueCoercionDispatcher {

    /** Package name for {@code java.util.*} types referenced below. */
    private static final String JAVA_UTIL = "java.util";

    /** Package name for {@code java.time.*} types referenced below. */
    private static final String JAVA_TIME = "java.time";

    /** Package name for {@code java.math.*} types referenced below. */
    private static final String JAVA_MATH = "java.math";

    /** Package name for {@code java.lang.*} types referenced below. */
    private static final String JAVA_LANG = "java.lang";

    /** Method-call template used for every {@code PatchValueCoercion.toX(value)} dispatch. */
    private static final String COERCE_CALL_TEMPLATE = "$T.$N($N)";

    /** Coercion method name shared by {@link java.time.OffsetDateTime} and {@link java.time.ZonedDateTime}. */
    private static final String TO_OFFSET_DATE_TIME = "toOffsetDateTime";

    /**
     * Lookup from the boxed {@link TypeName} of a target field to the
     * name of the {@code PatchValueCoercion.toX} method that knows
     * how to coerce a JSON-tree value into it. Entries with
     * insertion order preserved so the generated source remains
     * deterministic if anyone ever iterates the map. Both
     * {@link java.time.OffsetDateTime} and
     * {@link java.time.ZonedDateTime} share the {@code toOffsetDateTime}
     * helper because the runtime parser accepts the same ISO-8601
     * shape and an {@link java.time.OffsetDateTime} is implicitly
     * convertible to a {@link java.time.ZonedDateTime} via the
     * application's date conversion infrastructure.
     */
    private static final Map<ClassName, String> COERCION_METHOD_BY_TYPE = buildCoercionMethodLookup();

    private PatchValueCoercionDispatcher() {

        // Not instantiable
    }

    /**
     * Returns the {@link CodeBlock} that produces a target-typed
     * value at runtime from the raw {@code Object} held in the
     * given local variable. The block is suitable for substituting
     * directly into a {@code builder.field(...)} setter call.
     *
     * <p>
     * For a known JSON-tree-friendly type ({@link String},
     * {@link Boolean}, the temporal types, {@link java.util.UUID},
     * {@link java.math.BigDecimal} / {@link java.math.BigInteger},
     * the boxed numerics, or any enum) the block becomes
     * {@code PatchValueCoercion.toX(rawLocal)}. For an enum
     * specifically the form is
     * {@code PatchValueCoercion.toEnum(EnumType.class, rawLocal)}.
     * For everything else (custom value types, JPA relationships
     * caught upstream, …) the block falls back to the existing
     * {@code (TargetType) rawLocal} cast — preserving the
     * pre-coercion behaviour for cases the helper does not know
     * how to convert.
     * </p>
     *
     * @param  fieldType the target field's JavaPoet type.
     * @param  rawLocal  the name of the local variable holding the
     *                   untyped JSON-tree value.
     * @return           the {@link CodeBlock} producing the
     *                   strongly-typed value.
     */
    static CodeBlock coerce(final TypeName fieldType, final String rawLocal) {

        final TypeName boxed = fieldType.box();
        final String methodName = lookupMethodName(boxed);

        if (methodName == null) {

            return CodeBlock.of("($T) $N", boxed, rawLocal);
        }
        return CodeBlock.of(COERCE_CALL_TEMPLATE, SpringClassNames.PATCH_VALUE_COERCION, methodName, rawLocal);
    }

    /**
     * Variant of {@link #coerce(TypeName, String)} that emits the
     * enum-specific overload when {@code isEnum} is true. The
     * caller passes {@code true} when the target field's
     * {@link com.squareup.javapoet.ClassName} represents an
     * {@link Enum} subclass — information that cannot be inferred
     * from {@link TypeName} alone, since JavaPoet does not preserve
     * enum-vs-class distinction.
     *
     * @param  fieldType the target field's JavaPoet type.
     * @param  isEnum    whether the target type is an enum.
     * @param  rawLocal  the name of the local variable holding the
     *                   untyped JSON-tree value.
     * @return           the coercion {@link CodeBlock}.
     */
    static CodeBlock coerce(final TypeName fieldType, final boolean isEnum, final String rawLocal) {

        if (isEnum && fieldType instanceof final ClassName enumClass) {

            return CodeBlock.of("$T.toEnum($T.class, $N)", SpringClassNames.PATCH_VALUE_COERCION, enumClass, rawLocal);
        }
        return coerce(fieldType, rawLocal);
    }

    private static String lookupMethodName(final TypeName boxed) {

        if (boxed instanceof final ClassName className) {

            return COERCION_METHOD_BY_TYPE.get(className);
        }
        return null;
    }

    private static Map<ClassName, String> buildCoercionMethodLookup() {

        final Map<ClassName, String> lookup = new LinkedHashMap<>();
        lookup.put(ClassName.get(JAVA_UTIL, "UUID"), "toUuid");
        lookup.put(ClassName.get(JAVA_TIME, "Instant"), "toInstant");
        lookup.put(ClassName.get(JAVA_TIME, "LocalDate"), "toLocalDate");
        lookup.put(ClassName.get(JAVA_TIME, "LocalDateTime"), "toLocalDateTime");
        lookup.put(ClassName.get(JAVA_TIME, "OffsetDateTime"), TO_OFFSET_DATE_TIME);
        lookup.put(ClassName.get(JAVA_TIME, "ZonedDateTime"), TO_OFFSET_DATE_TIME);
        lookup.put(ClassName.get(JAVA_MATH, "BigDecimal"), "toBigDecimal");
        lookup.put(ClassName.get(JAVA_MATH, "BigInteger"), "toBigInteger");
        lookup.put(ClassName.get(JAVA_LANG, "String"), "toStringValue");
        lookup.put(ClassName.get(JAVA_LANG, "Boolean"), "toBooleanValue");
        lookup.put(ClassName.get(JAVA_LANG, "Long"), "toLongValue");
        lookup.put(ClassName.get(JAVA_LANG, "Integer"), "toIntValue");
        lookup.put(ClassName.get(JAVA_LANG, "Short"), "toShortValue");
        lookup.put(ClassName.get(JAVA_LANG, "Byte"), "toByteValue");
        lookup.put(ClassName.get(JAVA_LANG, "Double"), "toDoubleValue");
        lookup.put(ClassName.get(JAVA_LANG, "Float"), "toFloatValue");
        return Collections.unmodifiableMap(lookup);
    }
}
