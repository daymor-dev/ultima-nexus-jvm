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
 * Unit tests for {@link Secured} verifying annotation metadata
 * and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecuredTest {

    /** Attribute name constant. */
    private static final String ATTR_READ_ROLES = "readRoles";

    /** Attribute name constant. */
    private static final String ATTR_WRITE_ROLES = "writeRoles";

    /** Attribute name constant. */
    private static final String ATTR_DELETE_ROLES = "deleteRoles";

    /** Attribute name constant. */
    private static final String ATTR_PRE_AUTHORIZE = "preAuthorize";

    /** Attribute name constant. */
    private static final String ATTR_FIELD_ACCESS = "fieldAccess";

    /** Attribute name constant. */
    private static final String ATTR_CSRF = "csrf";

    /** Attribute name constant. */
    private static final String ATTR_CORS = "cors";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetentionSoBundleCarriesIt() {

            final Retention retention = Secured.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypesAndBundlingAnnotations() {

            final Target target = Secured.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactlyInAnyOrder(ElementType.TYPE, ElementType.ANNOTATION_TYPE);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultReadRolesToEmptyArray() throws NoSuchMethodException {

            assertThat(Secured.class.getDeclaredMethod(ATTR_READ_ROLES).getDefaultValue()).isEqualTo(new String[0]);
        }

        @Test
        void shouldDefaultWriteRolesToEmptyArray() throws NoSuchMethodException {

            assertThat(Secured.class.getDeclaredMethod(ATTR_WRITE_ROLES).getDefaultValue()).isEqualTo(new String[0]);
        }

        @Test
        void shouldDefaultDeleteRolesToEmptyArray() throws NoSuchMethodException {

            assertThat(Secured.class.getDeclaredMethod(ATTR_DELETE_ROLES).getDefaultValue()).isEqualTo(new String[0]);
        }

        @Test
        void shouldDefaultPreAuthorizeToPreAuthAnnotationInstance() throws NoSuchMethodException {

            assertThat(Secured.class.getDeclaredMethod(ATTR_PRE_AUTHORIZE).getDefaultValue())
                .isInstanceOf(PreAuth.class);
        }

        @Test
        void shouldDefaultFieldAccessToFalse() throws NoSuchMethodException {

            assertThat(Secured.class.getDeclaredMethod(ATTR_FIELD_ACCESS).getDefaultValue()).isEqualTo(false);
        }

        @Test
        void shouldDefaultCsrfToDisabled() throws NoSuchMethodException {

            assertThat(Secured.class.getDeclaredMethod(ATTR_CSRF).getDefaultValue()).isEqualTo(CsrfMode.DISABLED);
        }

        @Test
        void shouldDefaultCorsToCorsAnnotationInstance() throws NoSuchMethodException {

            assertThat(Secured.class.getDeclaredMethod(ATTR_CORS).getDefaultValue()).isInstanceOf(Cors.class);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(Secured.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_READ_ROLES, ATTR_WRITE_ROLES, ATTR_DELETE_ROLES, ATTR_PRE_AUTHORIZE,
                    ATTR_FIELD_ACCESS, ATTR_CSRF, ATTR_CORS);
        }
    }
}
