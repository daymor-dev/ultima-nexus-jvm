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

package dev.daymor.ultimanexus.jvm.processor.common.element;

import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GetterNames} extraction of field names from getter
 * method names and getter name generation from field names.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GetterNamesTest {

    /** Field name used in boolean getter tests. */
    private static final String ACTIVE_FIELD = "active";

    @Nested
    class ToFieldNameTests {

        @ParameterizedTest
        @CsvSource({
            "getName,  name", "getAge,   age", "getValue, value", "getX,     x"
        })
        void shouldExtractFieldNameWhenGetPrefixIsValid(final String methodName, final String expectedFieldName) {

            // Act
            final String result = GetterNames.toFieldName(methodName);

            // Assert
            assertThat(result).isEqualTo(expectedFieldName);
        }

        @ParameterizedTest
        @CsvSource({
            "isActive,  active", "isEnabled, enabled", "isX,       x"
        })
        void shouldExtractFieldNameWhenIsPrefixIsValid(final String methodName, final String expectedFieldName) {

            // Act
            final String result = GetterNames.toFieldName(methodName);

            // Assert
            assertThat(result).isEqualTo(expectedFieldName);
        }

        @Test
        void shouldReturnNullWhenGetPrefixHasNoUppercaseFollowing() {

            // Act
            final String result = GetterNames.toFieldName("get");

            // Assert
            assertThat(result).isNull();
        }

        @Test
        void shouldReturnNullWhenGetPrefixFollowedByLowercase() {

            // Act
            final String result = GetterNames.toFieldName("getname");

            // Assert
            assertThat(result).isNull();
        }

        @Test
        void shouldReturnNullWhenIsPrefixHasNoUppercaseFollowing() {

            // Act
            final String result = GetterNames.toFieldName("is");

            // Assert
            assertThat(result).isNull();
        }

        @Test
        void shouldReturnNullWhenMethodNameHasNoGetterPrefix() {

            // Act
            final String result = GetterNames.toFieldName("process");

            // Assert
            assertThat(result).isNull();
        }

        @Test
        void shouldReturnNullWhenMethodNameStartsWithSetPrefix() {

            // Act
            final String result = GetterNames.toFieldName("setName");

            // Assert
            assertThat(result).isNull();
        }
    }

    @Nested
    class ToGetterNameTests {

        @Test
        void shouldReturnGetPrefixedNameWhenTypeIsNotBoolean() {

            // Act
            final String result = GetterNames.toGetterName("name", TypeName.get(String.class));

            // Assert
            assertThat(result).isEqualTo("getName");
        }

        @Test
        void shouldReturnIsPrefixedNameWhenTypeIsPrimitiveBoolean() {

            // Act
            final String result = GetterNames.toGetterName(ACTIVE_FIELD, TypeName.BOOLEAN);

            // Assert
            assertThat(result).isEqualTo("isActive");
        }

        @Test
        void shouldReturnGetPrefixedNameWhenTypeIsBoxedBoolean() {

            // Act
            final String result = GetterNames.toGetterName(ACTIVE_FIELD, TypeName.get(Boolean.class));

            // Assert
            assertThat(result).isEqualTo("getActive");
        }

        @Test
        void shouldCapitalizeFirstLetterOfFieldName() {

            // Act
            final String result = GetterNames.toGetterName("x", TypeName.INT);

            // Assert
            assertThat(result).isEqualTo("getX");
        }
    }
}
