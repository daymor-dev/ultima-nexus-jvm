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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DtoNaming} verifying annotation metadata
 * and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DtoNamingTest {

    /** Attribute name constant. */
    private static final String ATTR_REQUEST_SUFFIX = "requestSuffix";

    /** Attribute name constant. */
    private static final String ATTR_RESPONSE_SUFFIX = "responseSuffix";

    /** Attribute name constant. */
    private static final String ATTR_PATCH_SUFFIX = "patchSuffix";

    /** Attribute name constant. */
    private static final String ATTR_DTO_SUFFIX = "dtoSuffix";

    /** Attribute name constant. */
    private static final String ATTR_MODEL_SUFFIX = "modelSuffix";

    /** Attribute name constant. */
    private static final String ATTR_DTO_PACKAGE = "dtoPackage";

    /** Attribute name constant. */
    private static final String ATTR_ENTITY_PACKAGE = "entityPackage";

    /** Attribute name constant. */
    private static final String ATTR_MODEL_PACKAGE = "modelPackage";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = DtoNaming.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            final Target target = DtoNaming.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactly(ElementType.TYPE);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultRequestSuffixToRequest() throws NoSuchMethodException {

            assertThat(DtoNaming.class.getDeclaredMethod(ATTR_REQUEST_SUFFIX).getDefaultValue()).isEqualTo("Request");
        }

        @Test
        void shouldDefaultResponseSuffixToResponse() throws NoSuchMethodException {

            assertThat(DtoNaming.class.getDeclaredMethod(ATTR_RESPONSE_SUFFIX).getDefaultValue()).isEqualTo("Response");
        }

        @Test
        void shouldDefaultPatchSuffixToPatchRequest() throws NoSuchMethodException {

            assertThat(DtoNaming.class.getDeclaredMethod(ATTR_PATCH_SUFFIX).getDefaultValue())
                .isEqualTo("PatchRequest");
        }

        @Test
        void shouldDefaultDtoSuffixToDto() throws NoSuchMethodException {

            assertThat(DtoNaming.class.getDeclaredMethod(ATTR_DTO_SUFFIX).getDefaultValue()).isEqualTo("Dto");
        }

        @Test
        void shouldDefaultModelSuffixToModel() throws NoSuchMethodException {

            assertThat(DtoNaming.class.getDeclaredMethod(ATTR_MODEL_SUFFIX).getDefaultValue()).isEqualTo("Model");
        }

        @Test
        void shouldDefaultDtoPackageToDto() throws NoSuchMethodException {

            assertThat(DtoNaming.class.getDeclaredMethod(ATTR_DTO_PACKAGE).getDefaultValue()).isEqualTo("dto");
        }

        @Test
        void shouldDefaultEntityPackageToPersistence() throws NoSuchMethodException {

            assertThat(DtoNaming.class.getDeclaredMethod(ATTR_ENTITY_PACKAGE).getDefaultValue())
                .isEqualTo("persistence");
        }

        @Test
        void shouldDefaultModelPackageToEmpty() throws NoSuchMethodException {

            assertThat(DtoNaming.class.getDeclaredMethod(ATTR_MODEL_PACKAGE).getDefaultValue()).isEqualTo("");
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(DtoNaming.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_REQUEST_SUFFIX, ATTR_RESPONSE_SUFFIX, ATTR_PATCH_SUFFIX,
                    ATTR_DTO_SUFFIX, ATTR_MODEL_SUFFIX, ATTR_DTO_PACKAGE, ATTR_ENTITY_PACKAGE, ATTR_MODEL_PACKAGE);
        }
    }
}
