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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CompositeConfigSource}, covering first-hit-wins
 * precedence, fall-through to a lower-precedence source, and the empty
 * cases.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CompositeConfigSourceTest {

    /** The configuration key under test. */
    private static final String KEY = "ultima-nexus.http.services.billing.base-url";

    /** The value the higher-precedence source supplies. */
    private static final String OVERRIDE = "https://billing-override.internal";

    /** The value the lower-precedence source supplies. */
    private static final String CENTRAL = "https://billing.internal";

    @Test
    void shouldPreferTheHigherPrecedenceSourceWhenBothHaveTheKey() {

        final ConfigSourcePort source = new CompositeConfigSource(List
            .of(new PropertiesConfigSource(Map.of(KEY, OVERRIDE)), new PropertiesConfigSource(Map.of(KEY, CENTRAL))));

        assertThat(source.get(KEY)).contains(OVERRIDE);
    }

    @Test
    void shouldFallThroughWhenTheHigherPrecedenceSourceLacksTheKey() {

        final ConfigSourcePort source = new CompositeConfigSource(
            List.of(new PropertiesConfigSource(Map.of()), new PropertiesConfigSource(Map.of(KEY, CENTRAL))));

        assertThat(source.get(KEY)).contains(CENTRAL);
    }

    @Test
    void shouldReportNothingWhenNoSourceHasTheKey() {

        final ConfigSourcePort source = new CompositeConfigSource(
            List.of(new PropertiesConfigSource(Map.of()), new PropertiesConfigSource(Map.of())));

        assertThat(source.get(KEY)).isEmpty();
    }

    @Test
    void shouldReportNothingWhenThereIsNoSource() {

        assertThat(new CompositeConfigSource(List.of()).get(KEY)).isEmpty();
    }
}
