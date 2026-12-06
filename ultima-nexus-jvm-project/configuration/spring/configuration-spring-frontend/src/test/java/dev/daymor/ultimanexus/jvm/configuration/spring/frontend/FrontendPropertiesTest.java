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

package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ui.DefaultTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiBaseTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;
import dev.daymor.ultimanexus.jvm.configuration.spring.frontend.FrontendProperties.Theme;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendProperties} theme resolution.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendPropertiesTest {

    /** The primary-color design-token key. */
    private static final String PRIMARY = "color.primary";

    /** A sample custom theme name. */
    private static final String CORPORATE = "corporate";

    /** A sample primary-color override. */
    private static final String PRIMARY_COLOR = "#0057b8";

    @Test
    void shouldReturnFrameworkDefaultWhenNoThemeConfigured() {

        final FrontendProperties properties = new FrontendProperties(null, null, null, null, null);

        final UiTheme resolved = properties.resolveTheme();

        assertThat(resolved.name()).isEqualTo(DefaultTheme.get().name());
        assertThat(resolved.tokens()).containsAllEntriesOf(DefaultTheme.get().tokens());
    }

    @Test
    void shouldOverrideSingleTokenWhilePreservingTheRest() {

        final FrontendProperties properties
            = new FrontendProperties(new Theme(CORPORATE, Map.of(PRIMARY, PRIMARY_COLOR)), null, null, null, null);

        final UiTheme resolved = properties.resolveTheme();

        assertThat(resolved.name()).isEqualTo(CORPORATE);
        assertThat(resolved.tokens()).containsEntry(PRIMARY, PRIMARY_COLOR);
        assertThat(resolved.tokens().size()).isEqualTo(DefaultTheme.get().tokens().size());
    }

    @Test
    void shouldDefaultBaseThemeToAuraAndSchemeToOsFollowing() {

        final FrontendProperties properties = new FrontendProperties(null, null, null, null, null);

        assertThat(properties.resolveBaseTheme()).isEqualTo(UiBaseTheme.AURA);
        assertThat(properties.resolveColorScheme()).isEqualTo(UiColorScheme.LIGHT_DARK);
    }

    @Test
    void shouldHonorConfiguredBaseThemeAndColorScheme() {

        final FrontendProperties properties
            = new FrontendProperties(null, UiBaseTheme.LUMO, UiColorScheme.DARK, null, null);

        assertThat(properties.resolveBaseTheme()).isEqualTo(UiBaseTheme.LUMO);
        assertThat(properties.resolveColorScheme()).isEqualTo(UiColorScheme.DARK);
    }

    @Test
    void shouldReportNoRegistryServicesWhenThePageIsNotConfigured() {

        final FrontendProperties properties = new FrontendProperties(null, null, null, null, null);

        assertThat(properties.serviceRegistry().services()).isEmpty();
    }

    @Test
    void shouldReportTheConfiguredRegistryServices() {

        final String service = "billing";
        final FrontendProperties properties
            = new FrontendProperties(null, null, null, new FrontendProperties.ServiceRegistry(List.of(service)), null);

        assertThat(properties.serviceRegistry().services()).containsExactly(service);
    }

    @Test
    void shouldReportNoLanguagesWhenTheApplicationShipsNoTranslations() {

        final FrontendProperties properties = new FrontendProperties(null, null, null, null, null);

        assertThat(properties.resolveLocales()).isEmpty();
    }

    // The order matters: Vaadin negotiates the browser's Accept-Language against this list, so the
    // first declared language is the one an unmatched reader gets.
    @Test
    void shouldResolveTheDeclaredLanguagesInOrder() {

        final FrontendProperties properties = new FrontendProperties(null, null, null, null, List.of("en", "fr", "ja"));

        assertThat(properties.resolveLocales()).containsExactly(Locale.ENGLISH, Locale.FRENCH, Locale.JAPANESE);
    }
}
