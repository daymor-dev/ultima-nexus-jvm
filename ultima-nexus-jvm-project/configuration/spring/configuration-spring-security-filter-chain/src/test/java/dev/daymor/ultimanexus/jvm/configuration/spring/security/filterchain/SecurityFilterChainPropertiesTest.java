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

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecurityFilterChainProperties}: the defaults it binds, including when only part of a
 * nested block is configured.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityFilterChainPropertiesTest {

    /** The properties' prefix. */
    private static final String PREFIX = "ultima-nexus.security.filter-chain";

    /** A max-age other than the default. */
    private static final long TEN_MINUTES = 600L;

    @Test
    void shouldBeOnByDefault() {

        assertThat(bind(Map.of(PREFIX + ".csrf", "ENABLED")).enabled()).isTrue();
    }

    // Setting one HSTS key must not bind the others as false and switch the header off.
    @Test
    void shouldKeepHstsOnWhenOnlyItsMaxAgeIsSet() {

        final SecurityFilterChainProperties.HstsProperties hsts
            = bind(Map.of(PREFIX + ".hsts.max-age-seconds", String.valueOf(TEN_MINUTES))).hsts();

        assertThat(hsts).isNotNull();
        assertThat(hsts.enabled()).isTrue();
        assertThat(hsts.includeSubdomains()).isTrue();
        assertThat(hsts.preload()).isFalse();
        assertThat(hsts.maxAgeSeconds()).isEqualTo(TEN_MINUTES);
    }

    @Test
    void shouldHonourAnExplicitlyDisabledHsts() {

        final SecurityFilterChainProperties.HstsProperties hsts
            = bind(Map.of(PREFIX + ".hsts.enabled", "false")).hsts();

        assertThat(hsts).isNotNull();
        assertThat(hsts.enabled()).isFalse();
    }

    private static SecurityFilterChainProperties bind(final Map<String, String> properties) {

        return new Binder(new MapConfigurationPropertySource(properties))
            .bind(PREFIX, SecurityFilterChainProperties.class)
            .get();
    }
}
