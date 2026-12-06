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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * Emits the write-path coercion converting a submitted {@code String} value into
 * an entity field's declared type.
 *
 * <p>
 * The generated views report their inputs as strings — the Vaadin form as a
 * {@code values.get("field")} map lookup, the htmx controller as a bare
 * {@code @RequestParam} variable — so the coercion is expressed over a raw
 * {@code String} expression the caller supplies. It converts that expression to
 * the target type, covering the common numeric and boolean primitives and their
 * boxes (a primitive through its {@code parseX} method, so no box is created only
 * to be unboxed, a box through its {@code valueOf}), {@code BigDecimal} / {@code BigInteger}, {@code UUID}, and passes
 * any
 * other type through as the raw string, which the compiler rejects when it does
 * not fit, surfacing the gap rather than silently mis-binding.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock raw = CodeBlock.of("values.get($S)", "title");
 *
 * CodeBlock expr = FrontendCoercion.coerce(raw, ClassName.get(String.class));
 * // -> values.get("title")
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendCoercion {

    /** Simple name of {@code java.math.BigDecimal}. */
    private static final String BIG_DECIMAL = "BigDecimal";

    /** Simple name of {@code java.math.BigInteger}. */
    private static final String BIG_INTEGER = "BigInteger";

    /** Simple name of {@code java.util.UUID}. */
    private static final String UUID = "UUID";

    /** {@code valueOf} static-parse template shared by the enum and boxed-primitive coercions. */
    private static final String VALUE_OF = "$T.valueOf($L)";

    private FrontendCoercion() {

        // Not instantiable
    }

    /**
     * Produces the coercion expression converting the given raw {@code String}
     * expression to the target type, treating the type as a plain reference type
     * (not an enum).
     *
     * @param  raw  the raw {@code String} expression to convert
     * @param  type the field's declared type
     * @return      the JavaPoet expression yielding the typed value
     */
    static CodeBlock coerce(final CodeBlock raw, final TypeName type) {

        return coerce(raw, type, false);
    }

    /**
     * Produces the coercion expression converting the given raw {@code String}
     * expression to the target type.
     *
     * <p>
     * When {@code isEnum} is set the submitted name is parsed through the enum's
     * {@code valueOf}, so a form's string value round-trips to the declared enum
     * constant; otherwise the type is coerced as a numeric, boolean, or reference
     * type.
     * </p>
     *
     * @param  raw    the raw {@code String} expression to convert
     * @param  type   the field's declared type
     * @param  isEnum whether the declared type is an enum
     * @return        the JavaPoet expression yielding the typed value
     */
    static CodeBlock coerce(final CodeBlock raw, final TypeName type, final boolean isEnum) {

        if (isEnum && type instanceof final ClassName enumType) {

            return CodeBlock.of(VALUE_OF, enumType, raw);
        }
        final CodeBlock numericOrBoolean;

        if (type.isPrimitive()) {

            numericOrBoolean = coercePrimitive(raw, type);
        } else {

            numericOrBoolean = coercePrimitiveBox(raw, type);
        }

        if (numericOrBoolean == null) {

            return coerceReferenceType(raw, type);
        }
        return numericOrBoolean;
    }

    private static @Nullable CodeBlock coercePrimitive(final CodeBlock raw, final TypeName primitive) {

        final CodeBlock result;

        if (primitive.equals(TypeName.LONG)) {

            result = parse(Long.class, "parseLong", raw);
        } else if (primitive.equals(TypeName.INT)) {

            result = parse(Integer.class, "parseInt", raw);
        } else if (primitive.equals(TypeName.DOUBLE)) {

            result = parse(Double.class, "parseDouble", raw);
        } else if (primitive.equals(TypeName.BOOLEAN)) {

            result = parse(Boolean.class, "parseBoolean", raw);
        } else {

            result = null;
        }
        return result;
    }

    private static @Nullable CodeBlock coercePrimitiveBox(final CodeBlock raw, final TypeName boxed) {

        final CodeBlock result;

        if (boxed.equals(TypeName.LONG.box())) {

            result = valueOf(Long.class, raw);
        } else if (boxed.equals(TypeName.INT.box())) {

            result = valueOf(Integer.class, raw);
        } else if (boxed.equals(TypeName.DOUBLE.box())) {

            result = valueOf(Double.class, raw);
        } else if (boxed.equals(TypeName.BOOLEAN.box())) {

            result = valueOf(Boolean.class, raw);
        } else {

            result = null;
        }
        return result;
    }

    private static CodeBlock coerceReferenceType(final CodeBlock raw, final TypeName type) {

        final CodeBlock result;

        if (type instanceof final ClassName className) {

            result = coerceClass(raw, className);
        } else {

            result = raw;
        }
        return result;
    }

    private static CodeBlock coerceClass(final CodeBlock raw, final ClassName className) {

        final String simpleName = className.simpleName();
        final CodeBlock result;

        if (BIG_DECIMAL.equals(simpleName) || BIG_INTEGER.equals(simpleName)) {

            result = CodeBlock.of("new $T($L)", className, raw);
        } else if (UUID.equals(simpleName)) {

            result = CodeBlock.of("$T.fromString($L)", className, raw);
        } else {

            result = raw;
        }
        return result;
    }

    private static CodeBlock parse(final Class<?> boxType, final String method, final CodeBlock raw) {

        return CodeBlock.of("$T.$N($L)", boxType, method, raw);
    }

    private static CodeBlock valueOf(final Class<?> boxType, final CodeBlock raw) {

        return CodeBlock.of(VALUE_OF, boxType, raw);
    }
}
