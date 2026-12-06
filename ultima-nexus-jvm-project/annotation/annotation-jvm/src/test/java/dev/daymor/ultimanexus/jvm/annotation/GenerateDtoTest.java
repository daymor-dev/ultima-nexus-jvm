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
 * Unit tests for {@link GenerateDto} verifying annotation metadata
 * and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateDtoTest {

    /** Attribute name constant. */
    private static final String ATTR_MODE = "mode";

    /** Attribute name constant. */
    private static final String ATTR_REQUEST = "request";

    /** Attribute name constant. */
    private static final String ATTR_RESPONSE = "response";

    /** Attribute name constant. */
    private static final String ATTR_PATCH = "patch";

    /** Attribute name constant. */
    private static final String ATTR_DTO = "dto";

    /** Attribute name constant. */
    private static final String ATTR_MAPPER = "mapper";

    /** Attribute name constant. */
    private static final String ATTR_DTO_MAPPER = "dtoMapper";

    /** Attribute name constant. */
    private static final String ATTR_ENTITY_MAPPER = "entityMapper";

    /** Attribute name constant. */
    private static final String ATTR_VALIDATION_GROUPS = "validationGroups";

    /** Attribute name constant. */
    private static final String ATTR_CREATE_GROUPS = "createGroups";

    /** Attribute name constant. */
    private static final String ATTR_REPLACE_GROUPS = "replaceGroups";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = GenerateDto.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            final Target target = GenerateDto.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactly(ElementType.TYPE);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultModeToSplit() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_MODE).getDefaultValue())
                .isEqualTo(GenerateDtoMode.SPLIT);
        }

        @Test
        void shouldDefaultRequestToVoidClass() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_REQUEST).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultResponseToVoidClass() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_RESPONSE).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultPatchToVoidClass() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_PATCH).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultDtoToVoidClass() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_DTO).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultMapperToVoidClass() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_MAPPER).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultDtoMapperToVoidClass() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_DTO_MAPPER).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultEntityMapperToVoidClass() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_ENTITY_MAPPER).getDefaultValue()).isEqualTo(void.class);
        }

        @Test
        void shouldDefaultValidationGroupsToEmptyArray() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_VALIDATION_GROUPS).getDefaultValue())
                .isEqualTo(new Class<?>[0]);
        }

        @Test
        void shouldDefaultCreateGroupsToEmptyArray() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_CREATE_GROUPS).getDefaultValue())
                .isEqualTo(new Class<?>[0]);
        }

        @Test
        void shouldDefaultReplaceGroupsToEmptyArray() throws NoSuchMethodException {

            assertThat(GenerateDto.class.getDeclaredMethod(ATTR_REPLACE_GROUPS).getDefaultValue())
                .isEqualTo(new Class<?>[0]);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(GenerateDto.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_MODE, ATTR_REQUEST, ATTR_RESPONSE, ATTR_PATCH, ATTR_DTO, ATTR_MAPPER,
                    ATTR_DTO_MAPPER, ATTR_ENTITY_MAPPER, ATTR_VALIDATION_GROUPS, ATTR_CREATE_GROUPS,
                    ATTR_REPLACE_GROUPS);
        }
    }
}
