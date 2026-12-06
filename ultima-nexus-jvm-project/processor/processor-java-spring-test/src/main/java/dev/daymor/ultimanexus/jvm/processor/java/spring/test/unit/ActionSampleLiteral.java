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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit;

import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SampleValues;

/**
 * Produces a Java literal {@link CodeBlock} for a value of a given type,
 * used to build a sample business-action command in a generated unit
 * test.
 *
 * <p>
 * Strings get a {@code "Sample <name>"} value, every integral numeric
 * {@code 100}, floating-point {@code 100.0}, booleans {@code true}, and a
 * {@link UUID} a fresh {@code UUID.randomUUID()}. A type the helper cannot
 * sample (an enum, temporal, or nested object) returns {@code null} so the
 * caller skips that action's unit test rather than emitting an
 * uncompilable literal.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ActionSampleLiteral {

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
     * Returns a Java literal for the type, or {@code null} when the type
     * cannot be sampled.
     *
     * @param  type the value type
     * @param  name the parameter name (seeds the string sample)
     * @return      the literal code block, or {@code null} to skip
     */
    static @Nullable CodeBlock of(final TypeName type, final String name) {

        final CodeBlock result;

        if (ClassName.get(String.class).equals(type)) {

            result = CodeBlock.of("$S", SampleValues.forStringField(name));
        } else if (ClassName.get(UUID.class).equals(type)) {

            result = CodeBlock.of("$T.randomUUID()", UUID.class);
        } else if (INTEGRAL_TYPES.contains(type)) {

            result = CodeBlock.of("100");
        } else if (DECIMAL_TYPES.contains(type)) {

            result = CodeBlock.of("100.0");
        } else if (BOOLEAN_TYPES.contains(type)) {

            result = CodeBlock.of("true");
        } else {

            result = null;
        }
        return result;
    }
}
