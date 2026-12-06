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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties.CsrfPolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CsrfProtection}'s decisions.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CsrfProtectionTest {

    /** A chain carrying an interactive sign-in, and so a session. */
    private static final InteractiveLoginRequirement INTERACTIVE = () -> "/login";

    @Test
    void shouldProtectByDefaultWhenChainKeepsSession() {

        assertThat(CsrfProtection.applies(CsrfPolicy.AUTO, INTERACTIVE)).isTrue();
    }

    @Test
    void shouldNotProtectByDefaultWhenChainIsStateless() {

        assertThat(CsrfProtection.applies(CsrfPolicy.AUTO, null)).isFalse();
    }

    @Test
    void shouldProtectWhenEnabledEvenIfChainIsStateless() {

        assertThat(CsrfProtection.applies(CsrfPolicy.ENABLED, null)).isTrue();
    }

    @Test
    void shouldNotProtectWhenDisabledEvenIfChainKeepsSession() {

        assertThat(CsrfProtection.applies(CsrfPolicy.DISABLED, INTERACTIVE)).isFalse();
    }

    @Test
    void shouldTreatReadingMethodsAsSafe() {

        assertThat(CsrfProtection.isSafeMethod("GET") && CsrfProtection.isSafeMethod("HEAD")).isTrue();
    }

    @Test
    void shouldTreatWritingMethodsAsUnsafe() {

        assertThat(CsrfProtection.isSafeMethod("POST") || CsrfProtection.isSafeMethod("PATCH")).isFalse();
    }
}
