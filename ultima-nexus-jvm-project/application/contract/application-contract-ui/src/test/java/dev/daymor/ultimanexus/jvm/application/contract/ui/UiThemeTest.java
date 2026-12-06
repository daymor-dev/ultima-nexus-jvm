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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the vendor-neutral theme model shared by every renderer.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiThemeTest {

    /** Sample theme name. */
    private static final String CUSTOM = "custom";

    /** Sample theme token key. */
    private static final String PRIMARY = "color.primary";

    /** Sample theme token value. */
    private static final String BLACK = "#000000";

    /** Second theme token key, used to assert ordering. */
    private static final String SURFACE = "color.surface";

    /** Second theme token value. */
    private static final String WHITE = "#ffffff";

    @Test
    void shouldPreserveTokenOrderWhenBuiltFromLinkedSource() {

        final Map<String, String> source = new LinkedHashMap<>();
        source.put(PRIMARY, BLACK);
        source.put(SURFACE, WHITE);

        final UiTheme theme = new UiTheme(CUSTOM, source);

        assertThat(theme.tokens()).containsExactly(Map.entry(PRIMARY, BLACK), Map.entry(SURFACE, WHITE));
    }

    @Test
    void shouldRejectMutationWhenTokensExposedToCaller() {

        final UiTheme theme = new UiTheme(CUSTOM, Map.of(PRIMARY, BLACK));

        assertThatThrownBy(() -> theme.tokens().put(SURFACE, WHITE)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldIgnoreLaterSourceMutationWhenTokensCopiedAtConstruction() {

        final Map<String, String> source = new LinkedHashMap<>();
        source.put(PRIMARY, BLACK);
        final UiTheme theme = new UiTheme(CUSTOM, source);

        source.put(SURFACE, WHITE);

        assertThat(theme.tokens()).hasSize(1).containsEntry(PRIMARY, BLACK);
    }

    @Test
    void shouldRejectNullNameWhenBuildingTheme() {

        assertThatThrownBy(() -> new UiTheme(null, Map.of())).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldProvideDefaultThemeWhenNoneDeclared() {

        final UiTheme theme = DefaultTheme.get();

        assertThat(theme.name()).isEqualTo(DefaultTheme.NAME);
        assertThat(theme.tokens()).containsKey(PRIMARY);
    }
}
