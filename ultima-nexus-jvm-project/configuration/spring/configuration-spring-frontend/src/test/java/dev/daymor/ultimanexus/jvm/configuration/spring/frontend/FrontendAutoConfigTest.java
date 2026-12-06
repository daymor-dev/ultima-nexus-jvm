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

import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearance;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearanceSource;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiBaseTheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiColorScheme;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTheme;
import dev.daymor.ultimanexus.jvm.configuration.spring.frontend.FrontendAutoConfig.HtmxThemeConfiguration;
import dev.daymor.ultimanexus.jvm.configuration.spring.frontend.FrontendAutoConfig.VaadinThemeConfiguration;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxThemeController;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin.VaadinThemeInjector;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendAutoConfig} backend theme wiring.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendAutoConfigTest {

    /** The declaration a device-following scheme renders. */
    private static final String LIGHT_DARK_DECLARATION = "color-scheme: light dark;";

    /** The declaration an always-light scheme renders. */
    private static final String LIGHT_DECLARATION = "color-scheme: light;";

    /**
     * An absent appearance source, standing for an application that offers no switch.
     *
     * @return a provider holding nothing.
     */
    private static SimpleObjectProvider<UiAppearanceSource> emptyProvider() {

        return new SimpleObjectProvider<>(null);
    }

    @Test
    void shouldResolveThemeBeanFromProperties() {

        final FrontendProperties properties = new FrontendProperties(null, null, null, null, null);

        final UiTheme theme = new FrontendAutoConfig().ultimaNexusUiTheme(properties);

        assertThat(theme.tokens()).containsKey("color.primary");
    }

    @Test
    void shouldBuildVaadinThemeInjectorFromResolvedTheme() {

        final FrontendProperties properties
            = new FrontendProperties(null, UiBaseTheme.AURA, UiColorScheme.DARK, null, null);
        final UiTheme theme = new FrontendAutoConfig().ultimaNexusUiTheme(properties);

        final VaadinThemeInjector injector
            = new VaadinThemeConfiguration().ultimaNexusVaadinThemeInjector(theme, properties, emptyProvider());

        assertThat(injector).isNotNull();
    }

    // An application that offers no switch must still start, and must behave as it did before one
    // existed: a missing source is not a configuration error.
    @Test
    void shouldStartWithoutAnAppearanceSourceWhenTheApplicationOffersNoSwitch() {

        final FrontendProperties properties
            = new FrontendProperties(null, UiBaseTheme.AURA, UiColorScheme.LIGHT_DARK, null, null);
        final UiTheme theme = new FrontendAutoConfig().ultimaNexusUiTheme(properties);

        final VaadinThemeInjector injector
            = new VaadinThemeConfiguration().ultimaNexusVaadinThemeInjector(theme, properties, emptyProvider());

        assertThat(injector.stylesFor(UiAppearance.SYSTEM)).contains(LIGHT_DARK_DECLARATION);
    }

    // The whole point of the per-person seam: the application ships one scheme and a choice
    // overrides it, so the two must render differently from the same injector.
    @Test
    void shouldRenderTheChosenAppearanceRatherThanTheApplicationDefault() {

        final FrontendProperties properties
            = new FrontendProperties(null, UiBaseTheme.AURA, UiColorScheme.LIGHT_DARK, null, null);
        final UiTheme theme = new FrontendAutoConfig().ultimaNexusUiTheme(properties);

        final VaadinThemeInjector injector = new VaadinThemeConfiguration().ultimaNexusVaadinThemeInjector(theme,
            properties, new SimpleObjectProvider<>(UiAppearanceSource.ofSystem()));

        assertThat(injector.stylesFor(UiAppearance.DARK)).contains("color-scheme: dark;");
        assertThat(injector.stylesFor(UiAppearance.LIGHT)).contains(LIGHT_DECLARATION);
        assertThat(injector.stylesFor(UiAppearance.SYSTEM)).contains(LIGHT_DARK_DECLARATION);
    }

    @Test
    void shouldBuildHtmxThemeControllerFromResolvedTheme() {

        final FrontendProperties properties = new FrontendProperties(null, null, UiColorScheme.LIGHT, null, null);
        final UiTheme theme = new FrontendAutoConfig().ultimaNexusUiTheme(properties);

        final HtmxThemeController controller
            = new HtmxThemeConfiguration().ultimaNexusHtmxThemeController(theme, properties);

        assertThat(controller.themeCss().getBody()).contains(LIGHT_DECLARATION);
    }

    /**
     * An {@code ObjectProvider} holding one optional bean.
     *
     * <p>
     * Hand-written rather than mocked because only {@code getIfAvailable} is exercised, and a
     * mock of a 10-method interface would hide which one the code under test actually calls.
     * </p>
     *
     * @param <T>  the bean type.
     * @param bean the bean to hand out, or {@code null} when none is configured.
     */
    private record SimpleObjectProvider<T>(@Nullable T bean) implements ObjectProvider<T> {

        @Override
        public T getObject() {

            return Objects.requireNonNull(bean, "no bean");
        }

        @Override
        @Nullable
        public T getIfAvailable() {

            return bean;
        }
    }
}
