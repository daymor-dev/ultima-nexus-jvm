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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.path;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebPathProperties} prefix resolution.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebPathPropertiesTest {

    /** A configured non-default prefix. */
    private static final String CUSTOM_PREFIX = "/rest";

    @Test
    void shouldDefaultApiPrefixToApiWhenUnset() {

        assertThat(new WebPathProperties(null).resolvedApiPrefix()).isEqualTo("/api");
    }

    @Test
    void shouldResolveBlankApiPrefixToRoot() {

        assertThat(new WebPathProperties("  ").resolvedApiPrefix()).isEmpty();
    }

    @Test
    void shouldKeepConfiguredApiPrefix() {

        assertThat(new WebPathProperties(CUSTOM_PREFIX).resolvedApiPrefix()).isEqualTo(CUSTOM_PREFIX);
    }
}
