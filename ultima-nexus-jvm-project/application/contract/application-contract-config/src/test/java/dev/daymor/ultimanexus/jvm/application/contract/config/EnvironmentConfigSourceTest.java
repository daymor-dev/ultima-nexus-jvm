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

package dev.daymor.ultimanexus.jvm.application.contract.config;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EnvironmentConfigSource}, covering the dotted-key to
 * shouting-snake-case translation a container platform requires, exact-name
 * lookups, and the precedence of a system property over the environment.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EnvironmentConfigSourceTest {

    /** The dotted key application code reads with. */
    private static final String DOTTED_KEY = "ultima-nexus.http.services.billing.base-url";

    /** The environment-variable spelling of that key. */
    private static final String ENVIRONMENT_KEY = "ULTIMA_NEXUS_HTTP_SERVICES_BILLING_BASE_URL";

    /** The configured value. */
    private static final String VALUE = "https://billing.internal";

    /** The value used when the key is set nowhere. */
    private static final String FALLBACK = "fallback";

    @Test
    void shouldReadTheEnvironmentVariableWhenTheKeyIsDotted() {

        final ConfigSourcePort source = new EnvironmentConfigSource(Map.of(ENVIRONMENT_KEY, VALUE));

        assertThat(source.get(DOTTED_KEY)).contains(VALUE);
    }

    @Test
    void shouldReadTheVariableWhenItsNameMatchesExactly() {

        final ConfigSourcePort source = new EnvironmentConfigSource(Map.of(DOTTED_KEY, VALUE));

        assertThat(source.get(DOTTED_KEY)).contains(VALUE);
    }

    @Test
    void shouldReportNothingWhenTheKeyIsSetNowhere() {

        final ConfigSourcePort source = new EnvironmentConfigSource(Map.of());

        assertThat(source.get(DOTTED_KEY)).isEmpty();
    }

    @Test
    void shouldUseTheFallbackWhenTheKeyIsSetNowhere() {

        final ConfigSourcePort source = new EnvironmentConfigSource(Map.of());

        assertThat(source.getOrDefault(DOTTED_KEY, FALLBACK)).isEqualTo(FALLBACK);
    }

    @Test
    void shouldPreferTheSystemPropertyOverTheEnvironmentVariable() {

        final String override = "https://billing-override.internal";
        System.setProperty(DOTTED_KEY, override);

        try {

            final ConfigSourcePort source = new EnvironmentConfigSource(Map.of(ENVIRONMENT_KEY, VALUE));

            assertThat(source.get(DOTTED_KEY)).contains(override);
        } finally {

            System.clearProperty(DOTTED_KEY);
        }
    }
}
