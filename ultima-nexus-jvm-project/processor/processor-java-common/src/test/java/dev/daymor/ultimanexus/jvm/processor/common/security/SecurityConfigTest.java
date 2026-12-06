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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SecurityConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityConfigTest {

    /** Sample component name. */
    private static final String TAX_ID_COMPONENT = "taxId";

    /** Sample component name. */
    private static final String SALARY_COMPONENT = "salary";

    @Nested
    class FactoryDefaults {

        @Test
        void shouldReturnDisabledShapeWhenDisabled() {

            final SecurityConfig config = SecurityConfig.disabled();

            assertThat(config.enabled()).isFalse();
            assertThat(config.roleMatrix()).isSameAs(SecurityRoleMatrix.empty());
            assertThat(config.preAuth()).isSameAs(SecurityPreAuthConfig.none());
            assertThat(config.fieldAccess()).isFalse();
            assertThat(config.csrfMode()).isEqualTo(CsrfMode.DISABLED);
            assertThat(config.cors()).isSameAs(SecurityCorsConfig.inherit());
            assertThat(config.restrictedFields()).isEmpty();
        }

        @Test
        void shouldReturnEnabledShapeWhenBare() {

            final SecurityConfig config = SecurityConfig.bare();

            assertThat(config.enabled()).isTrue();
            assertThat(config.roleMatrix().isEmpty()).isTrue();
            assertThat(config.preAuth().hasAnyExpression()).isFalse();
            assertThat(config.fieldAccess()).isFalse();
            assertThat(config.csrfMode()).isEqualTo(CsrfMode.DISABLED);
            assertThat(config.cors().overridesRuntime()).isFalse();
        }

        @Test
        void shouldReturnSameDisabledInstanceAcrossCalls() {

            assertThat(SecurityConfig.disabled()).isSameAs(SecurityConfig.disabled());
        }

        @Test
        void shouldReturnSameBareInstanceAcrossCalls() {

            assertThat(SecurityConfig.bare()).isSameAs(SecurityConfig.bare());
        }
    }

    @Nested
    class CanonicalConstructorInvariants {

        @Test
        void shouldRejectNullRoleMatrix() {

            assertThatThrownBy(() -> new SecurityConfig(true, null, SecurityPreAuthConfig.none(), false,
                CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of())).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("roleMatrix");
        }

        @Test
        void shouldRejectNullPreAuth() {

            assertThatThrownBy(() -> new SecurityConfig(true, SecurityRoleMatrix.empty(), null, false,
                CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of())).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("preAuth");
        }

        @Test
        void shouldRejectNullCsrfMode() {

            assertThatThrownBy(() -> new SecurityConfig(true, SecurityRoleMatrix.empty(), SecurityPreAuthConfig.none(),
                false, null, SecurityCorsConfig.inherit(), Map.of())).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("csrfMode");
        }

        @Test
        void shouldRejectNullCors() {

            assertThatThrownBy(() -> new SecurityConfig(true, SecurityRoleMatrix.empty(), SecurityPreAuthConfig.none(),
                false, CsrfMode.DISABLED, null, Map.of())).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("cors");
        }

        @Test
        void shouldRejectNullRestrictedFields() {

            assertThatThrownBy(() -> new SecurityConfig(true, SecurityRoleMatrix.empty(), SecurityPreAuthConfig.none(),
                false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), null)).isInstanceOf(NullPointerException.class)
                .hasMessageContaining("restrictedFields");
        }

        @Test
        void shouldPreserveRestrictedFieldsInsertionOrder() {

            final Map<String, RestrictedFieldConfig> source = new LinkedHashMap<>();
            source.put(TAX_ID_COMPONENT,
                new RestrictedFieldConfig(List.of("ADMIN"), true, true, MaskStrategy.LAST_FOUR));
            source.put(SALARY_COMPONENT,
                new RestrictedFieldConfig(List.of("PAYROLL"), true, false, MaskStrategy.EXCLUDE));

            final SecurityConfig config = new SecurityConfig(true, SecurityRoleMatrix.empty(),
                SecurityPreAuthConfig.none(), true, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), source);

            assertThat(config.restrictedFields()).containsExactlyEntriesOf(source);
            assertThat(config.restrictedFields().keySet()).containsExactly(TAX_ID_COMPONENT, SALARY_COMPONENT);
        }

        @Test
        void shouldRejectAttemptsToMutateExposedRestrictedFields() {

            final SecurityConfig config = SecurityConfig.bare();

            assertThatThrownBy(() -> config.restrictedFields().put(TAX_ID_COMPONENT, null))
                .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
