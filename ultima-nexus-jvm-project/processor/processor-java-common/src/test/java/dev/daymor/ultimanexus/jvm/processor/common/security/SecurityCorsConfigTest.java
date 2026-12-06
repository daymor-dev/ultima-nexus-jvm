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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SecurityCorsConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityCorsConfigTest {

    /** Sample origin used across tests. */
    private static final String ORIGIN = "https://admin.example.com";

    /** Sample method used across tests. */
    private static final String METHOD_GET = "GET";

    @Nested
    class FactoryDefaults {

        @Test
        void shouldReturnEmptyListsAndNoCredentialsWhenInherit() {

            final SecurityCorsConfig config = SecurityCorsConfig.inherit();

            assertThat(config.origins()).isEmpty();
            assertThat(config.methods()).isEmpty();
            assertThat(config.headers()).isEmpty();
            assertThat(config.allowCredentials()).isFalse();
            assertThat(config.overridesRuntime()).isFalse();
        }

        @Test
        void shouldReturnSameInheritInstanceAcrossCalls() {

            assertThat(SecurityCorsConfig.inherit()).isSameAs(SecurityCorsConfig.inherit());
        }
    }

    @Nested
    class CanonicalConstructorInvariants {

        @Test
        void shouldRejectNullOrigins() {

            assertThatThrownBy(() -> new SecurityCorsConfig(null, List.of(), List.of(), false))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("origins");
        }

        @Test
        void shouldRejectNullMethods() {

            assertThatThrownBy(() -> new SecurityCorsConfig(List.of(), null, List.of(), false))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("methods");
        }

        @Test
        void shouldRejectNullHeaders() {

            assertThatThrownBy(() -> new SecurityCorsConfig(List.of(), List.of(), null, false))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("headers");
        }

        @Test
        void shouldDefensivelyCopyOriginsSoSourceMutationsDoNotLeak() {

            final List<String> source = new ArrayList<>(List.of(ORIGIN));
            final SecurityCorsConfig config = new SecurityCorsConfig(source, List.of(), List.of(), false);

            source.add("https://other.example.com");

            assertThat(config.origins()).containsExactly(ORIGIN);
        }
    }

    @Nested
    class OverridesRuntime {

        @Test
        void shouldFlagOverrideWhenOriginsSet() {

            final SecurityCorsConfig config = new SecurityCorsConfig(List.of(ORIGIN), List.of(), List.of(), false);

            assertThat(config.overridesRuntime()).isTrue();
        }

        @Test
        void shouldFlagOverrideWhenAllowCredentialsSet() {

            final SecurityCorsConfig config = new SecurityCorsConfig(List.of(), List.of(), List.of(), true);

            assertThat(config.overridesRuntime()).isTrue();
        }
    }

    @Nested
    class CredentialsWildcardGuard {

        @Test
        void shouldFlagInvalidWhenCredentialsTrueAndWildcardInOrigins() {

            final SecurityCorsConfig config
                = new SecurityCorsConfig(List.of("*"), List.of(METHOD_GET), List.of(), true);

            assertThat(config.hasInvalidCredentialsWildcardPair()).isTrue();
        }

        @Test
        void shouldNotFlagInvalidWhenCredentialsFalseEvenWithWildcard() {

            final SecurityCorsConfig config
                = new SecurityCorsConfig(List.of("*"), List.of(METHOD_GET), List.of(), false);

            assertThat(config.hasInvalidCredentialsWildcardPair()).isFalse();
        }

        @Test
        void shouldNotFlagInvalidWhenCredentialsTrueAndNoWildcard() {

            final SecurityCorsConfig config
                = new SecurityCorsConfig(List.of(ORIGIN), List.of(METHOD_GET), List.of(), true);

            assertThat(config.hasInvalidCredentialsWildcardPair()).isFalse();
        }
    }
}
