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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests for {@link UiAppearance}. */
class UiAppearanceTest {

    /** A token no version of this enum has ever written. */
    private static final String UNKNOWN_TOKEN = "solarized";

    @Test
    void shouldKeepTheApplicationDefaultWhenFollowingTheDevice() {

        assertThat(UiAppearance.SYSTEM.resolve(UiColorScheme.LIGHT_DARK)).isEqualTo(UiColorScheme.LIGHT_DARK);
        assertThat(UiAppearance.SYSTEM.resolve(UiColorScheme.DARK_LIGHT)).isEqualTo(UiColorScheme.DARK_LIGHT);
    }

    @Test
    void shouldOverrideTheApplicationDefaultWhenAnAppearanceIsChosen() {

        assertThat(UiAppearance.LIGHT.resolve(UiColorScheme.DARK_LIGHT)).isEqualTo(UiColorScheme.LIGHT);
        assertThat(UiAppearance.DARK.resolve(UiColorScheme.LIGHT_DARK)).isEqualTo(UiColorScheme.DARK);
    }

    @Test
    void shouldFollowTheDeviceWhenTheStoredTokenIsAbsentOrNotUnderstood() {

        assertThat(UiAppearance.of(null)).isEqualTo(UiAppearance.SYSTEM);
        assertThat(UiAppearance.of("")).isEqualTo(UiAppearance.SYSTEM);
        assertThat(UiAppearance.of(UNKNOWN_TOKEN)).isEqualTo(UiAppearance.SYSTEM);
    }

    @Test
    void shouldReadBackEveryTokenItWrites() {

        for (final UiAppearance appearance: UiAppearance.values()) {

            assertThat(UiAppearance.of(appearance.token())).isEqualTo(appearance);
        }
    }

    @Test
    void shouldReadTheTokenWhateverCaseAndSpacingItWasStoredWith() {

        assertThat(UiAppearance.of(" DARK ")).isEqualTo(UiAppearance.DARK);
    }

    // A SYSTEM choice must not survive a round trip as the scheme it happened to resolve to: that
    // would freeze "follow my device" into whichever side was showing when it was first stored.
    @Test
    void shouldNotTurnFollowingTheDeviceIntoOneFixedChoiceWhenStoredAndReadBack() {

        final UiAppearance stored = UiAppearance.of(UiAppearance.SYSTEM.token());

        assertThat(stored).isEqualTo(UiAppearance.SYSTEM);
        assertThat(stored.resolve(UiColorScheme.DARK_LIGHT)).isEqualTo(UiColorScheme.DARK_LIGHT);
    }

    @Test
    void shouldFollowTheDeviceWhenNoSourceIsConfigured() {

        assertThat(UiAppearanceSource.ofSystem().currentAppearance()).isEqualTo(UiAppearance.SYSTEM);
    }
}
