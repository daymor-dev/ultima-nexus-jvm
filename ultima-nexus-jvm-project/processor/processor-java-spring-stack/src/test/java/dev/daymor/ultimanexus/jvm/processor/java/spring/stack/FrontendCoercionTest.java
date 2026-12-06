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

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the coercion of a submitted form value into a numeric or boolean field: a primitive field is parsed into
 * the primitive, never through a box it would unbox again, and a boxed field is parsed into its box.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendCoercionTest {

    /** The raw submitted value the coercion converts. */
    private static final CodeBlock RAW = CodeBlock.of("raw");

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
        "int, java.lang.Integer.parseInt(raw)", "long, java.lang.Long.parseLong(raw)",
        "double, java.lang.Double.parseDouble(raw)", "boolean, java.lang.Boolean.parseBoolean(raw)"
    })
    void shouldParsePrimitiveFieldWithoutBoxing(final String primitive, final String expected) {

        assertThat(FrontendCoercion.coerce(RAW, primitive(primitive))).hasToString(expected);
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
        "int, java.lang.Integer.valueOf(raw)", "long, java.lang.Long.valueOf(raw)",
        "double, java.lang.Double.valueOf(raw)", "boolean, java.lang.Boolean.valueOf(raw)"
    })
    void shouldParseBoxedFieldIntoItsBox(final String primitive, final String expected) {

        assertThat(FrontendCoercion.coerce(RAW, primitive(primitive).box())).hasToString(expected);
    }

    private static TypeName primitive(final String name) {

        return switch (name) {

            case "int" -> TypeName.INT;
            case "long" -> TypeName.LONG;
            case "double" -> TypeName.DOUBLE;
            case "boolean" -> TypeName.BOOLEAN;
            default -> throw new IllegalArgumentException(name);
        };
    }
}
